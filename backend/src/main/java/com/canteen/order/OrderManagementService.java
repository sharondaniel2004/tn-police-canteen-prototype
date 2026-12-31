package com.canteen.order;

import com.canteen.auth.User;
import com.canteen.auth.UserRepository;
import com.canteen.card.CardApproval;
import com.canteen.card.CardApprovalRepository;
import com.canteen.cart.CartService;
import com.canteen.catalog.ProductRepository;
import com.canteen.catalog.ProductUnitType;
import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import com.canteen.common.CanteenStatusService;
import com.canteen.common.HashUtil;
import com.canteen.payment.MockPaymentGateway;
import com.canteen.payment.Payment;
import com.canteen.payment.PaymentGateway;
import com.canteen.payment.PaymentRepository;
import com.canteen.payment.PaymentWebhookEvent;
import com.canteen.payment.PaymentWebhookEventRepository;
import com.canteen.payment.RazorpayTestPaymentGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class OrderManagementService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.of(
            OrderStatus.RECEIVED, Set.of(OrderStatus.PACKING, OrderStatus.CANCELLED),
            OrderStatus.PACKING, Set.of(OrderStatus.READY, OrderStatus.CANCELLED),
            OrderStatus.READY, Set.of(OrderStatus.COLLECTED, OrderStatus.EXPIRED),
            OrderStatus.COLLECTED, Set.of(),
            OrderStatus.CANCELLED, Set.of(),
            OrderStatus.EXPIRED, Set.of(),
            OrderStatus.PENDING_PAYMENT, Set.of(OrderStatus.RECEIVED, OrderStatus.CANCELLED, OrderStatus.EXPIRED)
    );

    private static final List<OrderStatus> STAFF_BOARD_STATUSES = List.of(
            OrderStatus.RECEIVED,
            OrderStatus.PACKING,
            OrderStatus.READY,
            OrderStatus.COLLECTED,
            OrderStatus.CANCELLED,
            OrderStatus.EXPIRED
    );

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockHoldRepository stockHoldRepository;
    private final OrderEventRepository orderEventRepository;
    private final CardApprovalRepository cardApprovalRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CartService cartService;
    private final AppSettingService settingService;
    private final CanteenStatusService canteenStatusService;
    private final MockPaymentGateway mockGateway;
    private final RazorpayTestPaymentGateway razorpayGateway;
    private final String activePaymentMode;

    public OrderManagementService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            StockHoldRepository stockHoldRepository,
            OrderEventRepository orderEventRepository,
            CardApprovalRepository cardApprovalRepository,
            PaymentRepository paymentRepository,
            PaymentWebhookEventRepository webhookEventRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            CartService cartService,
            AppSettingService settingService,
            MockPaymentGateway mockGateway,
            RazorpayTestPaymentGateway razorpayGateway,
            @Value("${app.payment-mode:MOCK}") String activePaymentMode
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.stockHoldRepository = stockHoldRepository;
        this.orderEventRepository = orderEventRepository;
        this.cardApprovalRepository = cardApprovalRepository;
        this.paymentRepository = paymentRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartService = cartService;
        this.settingService = settingService;
        this.canteenStatusService = new CanteenStatusService(settingService);
        this.mockGateway = mockGateway;
        this.razorpayGateway = razorpayGateway;
        this.activePaymentMode = activePaymentMode;
    }

    public record OrderItemDetail(
            Long id, Long productId, String nameEn, String nameTa,
            int qty, int removedQty, String unitType, int baseUnitQty,
            BigDecimal unitPrice, BigDecimal refundedAmount
    ) {}
    public record OrderEventDetail(String oldStatus, String newStatus, String note, Instant changedAt) {}
    public record OrderDetailView(
            Long id, String orderNumber, Long userId, String userName, String userGovtId,
            String status, BigDecimal total, BigDecimal refundedAmount,
            String cancelReason, String paymentMode, String paymentStatus,
            Instant createdAt, Instant expiresAt, Instant updatedAt,
            List<OrderItemDetail> items, List<OrderEventDetail> events,
            String pickupCode
    ) {}
    public record PayResult(OrderDetailView order, String pickupCode, String qrPayload) {}
    public record PickupQrInfo(String orderNumber, String payload) {}

    private PaymentGateway gateway() {
        return "RAZORPAY_TEST".equalsIgnoreCase(activePaymentMode) ? razorpayGateway : mockGateway;
    }

    @Transactional
    public PayResult payOrder(
            Long userId, Long orderId, String rawApprovalToken,
            String idempotencyKey, String gatewayPaymentId, String signature
    ) {
        String key = (idempotencyKey == null || idempotencyKey.isBlank())
                ? "pay_" + orderId + "_" + userId
                : idempotencyKey.trim();

        // Idempotency: repeated click returns existing payment result without double-charging
        var existingPay = paymentRepository.findByIdempotencyKey(key);
        if (existingPay.isPresent()) {
            Order ord = orderRepository.findByIdAndUserId(existingPay.get().getOrderId(), userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
            return new PayResult(toDetail(ord, true), null, null);
        }

        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));

        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ORDER_NOT_PENDING",
                    "This order is no longer waiting for payment.");
        }
        if (order.getExpiresAt() != null && order.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "HOLD_EXPIRED",
                    "Your stock hold expired. Please start checkout again.");
        }

        // Single-use short-lived card approval required before payment
        if (rawApprovalToken == null || rawApprovalToken.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_APPROVAL_REQUIRED",
                    "Please scan and verify your canteen card before paying.");
        }
        CardApproval approval = cardApprovalRepository.findByTokenHash(HashUtil.sha256Hex(rawApprovalToken.trim()))
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "CARD_APPROVAL_INVALID",
                        "Card verification approval is invalid. Please scan again."));
        if (!approval.getUserId().equals(userId) || !orderId.equals(approval.getOrderId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_APPROVAL_MISMATCH",
                    "Card verification does not match this order.");
        }
        if (approval.getUsedAt() != null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_APPROVAL_USED",
                    "Card verification was already used. Please scan your card again.");
        }
        if (approval.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CARD_APPROVAL_EXPIRED",
                    "Card verification expired. Please scan your card again.");
        }

        // Create & verify with active payment gateway
        PaymentGateway gw = gateway();
        var gwOrder = gw.createOrder(order.getOrderNumber(), order.getTotal());
        var verification = gw.verifyPayment(gwOrder.gatewayOrderId(), gatewayPaymentId, signature);
        if (!verification.verified()) {
            Payment failed = new Payment();
            failed.setOrderId(order.getId());
            failed.setMode(gw.mode());
            failed.setGatewayOrderId(gwOrder.gatewayOrderId());
            failed.setStatus("FAILED");
            failed.setAmount(order.getTotal());
            failed.setIdempotencyKey(key);
            paymentRepository.save(failed);
            recordEvent(order.getId(), order.getStatus().name(), order.getStatus().name(),
                    "Payment failed (" + gw.mode() + ")", userId);
            throw new ApiException(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_FAILED",
                    "Payment could not be verified. Your order was not sent to staff.");
        }

        // Mark single-use approval consumed
        approval.setUsedAt(Instant.now());
        cardApprovalRepository.save(approval);

        // Save verified payment
        Payment payment = new Payment();
        payment.setOrderId(order.getId());
        payment.setMode(gw.mode());
        payment.setGatewayOrderId(gwOrder.gatewayOrderId());
        payment.setGatewayPaymentId(verification.gatewayPaymentId());
        payment.setStatus("PAID");
        payment.setAmount(order.getTotal());
        payment.setIdempotencyKey(key);
        paymentRepository.save(payment);

        // Mark stock holds consumed (stock stays deducted)
        for (StockHold hold : stockHoldRepository.findByOrderIdAndReleasedFalse(order.getId())) {
            hold.setReleased(true);
            stockHoldRepository.save(hold);
        }

        // Generate 6-digit manual fallback code AND unguessable random QR token (both stored hashed)
        String rawPickupCode = String.format("%06d", RANDOM.nextInt(1_000_000));
        String rawQrToken = UUID.randomUUID().toString().replace("-", "");
        order.setPickupCodeHash(HashUtil.sha256Hex(rawPickupCode));
        order.setPickupCodeDisplay(rawPickupCode);
        order.setPickupTokenHash(HashUtil.sha256Hex(rawQrToken));
        order.setPickupTokenDisplay(rawQrToken);

        int expiryDays = settingService.getInt("collection_expiry_days", 1);
        order.setExpiresAt(Instant.now().plus(Duration.ofDays(Math.max(1, expiryDays))));

        transition(order, OrderStatus.RECEIVED, "Payment verified (" + gw.mode() + ")", userId);
        cartService.clearCart(userId);

        String qrPayload = "CANTEEN-PICKUP:" + order.getId() + ":" + rawQrToken;
        return new PayResult(toDetail(order, true), rawPickupCode, qrPayload);
    }

    @Transactional
    public String processWebhookIdempotent(String eventId, String mode, String rawPayload) {
        if (webhookEventRepository.existsByEventId(eventId)) {
            return "DUPLICATE_IGNORED";
        }
        PaymentWebhookEvent ev = new PaymentWebhookEvent();
        ev.setEventId(eventId);
        ev.setMode(mode);
        ev.setPayloadHash(HashUtil.sha256Hex(rawPayload == null ? "" : rawPayload));
        webhookEventRepository.save(ev);
        return "PROCESSED";
    }

    @Transactional(readOnly = true)
    public List<OrderDetailView> listUserOrders(Long userId) {
        return orderRepository.findByUserIdAndStatusNotOrderByCreatedAtDesc(userId, OrderStatus.PENDING_PAYMENT)
                .stream().map(o -> toDetail(o, true)).toList();
    }

    @Transactional(readOnly = true)
    public OrderDetailView getUserOrder(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        return toDetail(order, true);
    }

    @Transactional(readOnly = true)
    public PickupQrInfo verifyPickupQrOwnership(Long userId, Long orderId, String rawCode) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        if (order.getStatus() != OrderStatus.RECEIVED
                && order.getStatus() != OrderStatus.PACKING
                && order.getStatus() != OrderStatus.READY) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PICKUP_QR_UNAVAILABLE",
                    "Pickup QR is only available before the order is collected or cancelled.");
        }
        if (order.getPickupTokenDisplay() != null && order.getPickupTokenHash() != null) {
            return new PickupQrInfo(order.getOrderNumber(),
                    "CANTEEN-PICKUP:" + order.getId() + ":" + order.getPickupTokenDisplay());
        }
        // Backward compatibility for v1.0.1 orders created before pickup_token_display existed
        String effectiveCode = (rawCode != null && !rawCode.isBlank())
                ? rawCode.trim()
                : (order.getPickupCodeDisplay() != null ? order.getPickupCodeDisplay().trim() : "");
        if (effectiveCode.isEmpty() || order.getPickupCodeHash() == null
                || !order.getPickupCodeHash().equals(HashUtil.sha256Hex(effectiveCode))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PICKUP_CODE_INVALID", "Pickup code does not match.");
        }
        return new PickupQrInfo(order.getOrderNumber(), "CANTEEN-PICKUP:" + order.getId() + ":" + effectiveCode);
    }

    @Transactional
    public OrderDetailView cancelByUser(Long userId, Long orderId) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        if (!order.getUserId().equals(userId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found.");
        }
        if (order.getStatus() != OrderStatus.RECEIVED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CANNOT_CANCEL",
                    "Orders can only be cancelled before packing starts.");
        }
        return cancelAndRefundInternal(order, "Cancelled by user before packing", userId);
    }

    @Transactional(readOnly = true)
    public List<OrderDetailView> listStaffBoard() {
        return orderRepository.findByStatusInOrderByCreatedAtAsc(STAFF_BOARD_STATUSES)
                .stream().map(o -> toDetail(o, false)).toList();
    }

    @Transactional
    public OrderDetailView updateStatusByStaff(Long staffId, Long orderId, OrderStatus targetStatus, String note) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        if (targetStatus == OrderStatus.CANCELLED) {
            return cancelAndRefundInternal(order, note == null || note.isBlank() ? "Cancelled by staff" : note.trim(), staffId);
        }
        if (targetStatus == OrderStatus.COLLECTED && order.getStatus() == OrderStatus.COLLECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_COLLECTED",
                    "This order has already been collected.");
        }
        transition(order, targetStatus, note == null || note.isBlank() ? "Updated by staff" : note.trim(), staffId);
        return toDetail(order);
    }

    @Transactional
    public OrderDetailView removeMissingItem(Long staffId, Long orderId, Long itemId, int removeQty) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        if (order.getStatus() != OrderStatus.RECEIVED && order.getStatus() != OrderStatus.PACKING) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CANNOT_MODIFY",
                    "Missing items can only be removed before the order is marked Ready.");
        }

        OrderItem item = orderItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ITEM_NOT_FOUND", "Order item not found."));
        if (!item.getOrderId().equals(orderId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ITEM_MISMATCH", "Item does not belong to this order.");
        }
        int remainingQty = item.getQty() - item.getRemovedQty();
        if (removeQty <= 0 || removeQty > remainingQty) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_QTY",
                    "Remove quantity must be between 1 and " + remainingQty + ".");
        }

        BigDecimal refundAmount = ProductUnitType.calculateLineTotal(
                item.getUnitPrice(), removeQty, item.getBaseUnitQty());
        item.setRemovedQty(item.getRemovedQty() + removeQty);
        item.setRefundedAmount(item.getRefundedAmount().add(refundAmount));
        orderItemRepository.save(item);

        order.setRefundedAmount(order.getRefundedAmount().add(refundAmount));
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);

        paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(order.getId()).ifPresent(p -> {
            String refundId = gateway().refund(p.getGatewayPaymentId(), refundAmount, "Item unavailable during packing");
            p.setRefundId(refundId);
            p.setStatus("PARTIAL_REFUND");
            p.setUpdatedAt(Instant.now());
            paymentRepository.save(p);
        });

        String formattedRemoved = ProductUnitType.formatQty(
                ProductUnitType.parseOrDefault(item.getUnitType()), removeQty);
        recordEvent(order.getId(), order.getStatus().name(), order.getStatus().name(),
                "Removed " + formattedRemoved + " x " + item.getProductNameEn() + " (refund ₹" + refundAmount + ")", staffId);
        return toDetail(order);
    }

    @Transactional(readOnly = true)
    public OrderDetailView verifyPickupByStaff(String qrPayload, String orderNumber, String pickupCode) {
        Order order;
        boolean verifiedByToken = false;

        if (qrPayload != null && !qrPayload.isBlank()) {
            String trimmed = qrPayload.trim();
            if (!trimmed.startsWith("CANTEEN-PICKUP:")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "QR_INVALID",
                        "Invalid pickup QR code. Please scan a TN Police Canteen pickup QR.");
            }
            String[] parts = trimmed.split(":");
            if (parts.length != 3 || parts[1].isBlank() || parts[2].isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "QR_INVALID", "Invalid pickup QR format.");
            }
            Long id;
            try {
                id = Long.parseLong(parts[1].trim());
            } catch (NumberFormatException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "QR_INVALID", "Invalid order ID in pickup QR.");
            }
            String scannedSecret = parts[2].trim();
            order = orderRepository.findById(id)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));

            // Reject terminal orders before checking cleared hashes so staff get a clear reason
            assertOrderEligibleForPickup(order);

            String scannedHash = HashUtil.sha256Hex(scannedSecret);
            if (order.getPickupTokenHash() != null) {
                verifiedByToken = order.getPickupTokenHash().equals(scannedHash);
            } else if (order.getPickupCodeHash() != null) {
                // Backward compatibility for v1.0.1 orders created before pickup_token_hash
                verifiedByToken = order.getPickupCodeHash().equals(scannedHash);
            }
            if (!verifiedByToken) {
                throw new ApiException(HttpStatus.FORBIDDEN, "PICKUP_QR_INVALID",
                        "This pickup QR does not match the order or has already been invalidated.");
            }
        } else {
            if (orderNumber == null || orderNumber.isBlank() || pickupCode == null || pickupCode.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PICKUP_INPUT_REQUIRED",
                        "Scan a pickup QR or enter Order # and 6-digit pickup code.");
            }
            String code = pickupCode.trim();
            String rawNum = orderNumber.trim();
            var found = orderRepository.findByOrderNumberIgnoreCase(rawNum);
            if (found.isEmpty() && !rawNum.toUpperCase().startsWith("ORD-")) {
                found = orderRepository.findByOrderNumberIgnoreCase("ORD-" + rawNum);
            }
            order = found.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));

            assertOrderEligibleForPickup(order);

            if (order.getPickupCodeHash() == null || !order.getPickupCodeHash().equals(HashUtil.sha256Hex(code))) {
                throw new ApiException(HttpStatus.FORBIDDEN, "PICKUP_CODE_INVALID", "Pickup code does not match this order.");
            }
        }

        return toDetail(order);
    }

    private void assertOrderEligibleForPickup(Order order) {
        if (order.getStatus() == OrderStatus.COLLECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_COLLECTED",
                    "Order " + order.getOrderNumber() + " was already collected.");
        }
        if (order.getStatus() == OrderStatus.EXPIRED) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_EXPIRED",
                    "Order " + order.getOrderNumber() + " has expired and was refunded.");
        }
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_CANCELLED",
                    "Order " + order.getOrderNumber() + " was cancelled.");
        }
        if (order.getStatus() != OrderStatus.READY) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_NOT_READY",
                    "Order " + order.getOrderNumber() + " is currently " + order.getStatus()
                            + ". Only READY orders can be collected.");
        }
        if (order.getExpiresAt() != null && order.getExpiresAt().isBefore(Instant.now())) {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_EXPIRED",
                    "Order " + order.getOrderNumber() + " passed its 2-hour pickup window and cannot be collected.");
        }
    }

    private OrderDetailView cancelAndRefundInternal(Order order, String reason, Long actorId) {
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(order.getStatus(), Set.of());
        if (!allowed.contains(OrderStatus.CANCELLED)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TRANSITION",
                    "Cannot cancel order in status " + order.getStatus() + ".");
        }

        restoreOrderStockSorted(order);

        BigDecimal remainingRefund = order.getTotal().subtract(order.getRefundedAmount());
        if (remainingRefund.compareTo(BigDecimal.ZERO) > 0) {
            order.setRefundedAmount(order.getTotal());
            paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(order.getId()).ifPresent(p -> {
                String refundId = gateway().refund(p.getGatewayPaymentId(), remainingRefund, reason);
                p.setRefundId(refundId);
                p.setStatus("REFUNDED");
                p.setUpdatedAt(Instant.now());
                paymentRepository.save(p);
            });
        }

        order.setCancelReason(reason);
        transition(order, OrderStatus.CANCELLED, reason, actorId);
        return toDetail(order);
    }

    private void restoreOrderStockSorted(Order order) {
        List<OrderItem> items = orderItemRepository.findByOrderId(order.getId()).stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .toList();
        for (OrderItem item : items) {
            int qtyToRestore = item.getQty() - item.getRemovedQty();
            if (qtyToRestore > 0) {
                productRepository.findByIdForUpdate(item.getProductId()).ifPresent(p -> {
                    p.setStockQty(p.getStockQty() + qtyToRestore);
                    productRepository.save(p);
                });
            }
        }
    }

    private void transition(Order order, OrderStatus target, String note, Long actorId) {
        OrderStatus current = order.getStatus();
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(current, Set.of());
        if (!allowed.contains(target)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TRANSITION",
                    "Cannot move order from " + current + " to " + target + ".");
        }
        order.setStatus(target);
        Instant now = Instant.now();
        if (target == OrderStatus.READY) {
            int pickupHours = Math.max(1, settingService.getInt("collection_expiry_hours", 2));
            order.setExpiresAt(canteenStatusService.calculateReadyDeadline(now, pickupHours));
        }
        // Invalidate ALL pickup credentials on terminal states so old QRs/codes can never be reused
        if (target == OrderStatus.COLLECTED || target == OrderStatus.CANCELLED || target == OrderStatus.EXPIRED) {
            order.setPickupCodeDisplay(null);
            order.setPickupCodeHash(null);
            order.setPickupTokenDisplay(null);
            order.setPickupTokenHash(null);
        }
        order.setUpdatedAt(now);
        orderRepository.save(order);
        recordEvent(order.getId(), current.name(), target.name(), note, actorId);
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void expireUncollectedReadyOrders() {
        List<Order> overdue = orderRepository.findByStatusAndExpiresAtBefore(OrderStatus.READY, Instant.now());
        for (Order order : overdue) {
            Order lockedOrder = orderRepository.findByIdForUpdate(order.getId()).orElse(null);
            if (lockedOrder == null || lockedOrder.getStatus() != OrderStatus.READY) {
                continue;
            }
            restoreOrderStockSorted(lockedOrder);
            BigDecimal remainingRefund = lockedOrder.getTotal().subtract(lockedOrder.getRefundedAmount());
            if (remainingRefund.compareTo(BigDecimal.ZERO) > 0) {
                lockedOrder.setRefundedAmount(lockedOrder.getTotal());
                paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(lockedOrder.getId()).ifPresent(p -> {
                    String refundId = gateway().refund(p.getGatewayPaymentId(), remainingRefund,
                            "Uncollected after 2-hour pickup window");
                    p.setRefundId(refundId);
                    p.setStatus("REFUNDED");
                    p.setUpdatedAt(Instant.now());
                    paymentRepository.save(p);
                });
            }
            String reason = "Expired: not collected within 2 working hours after Ready. Stock restored & refund issued.";
            lockedOrder.setCancelReason(reason);
            transition(lockedOrder, OrderStatus.EXPIRED, reason, lockedOrder.getUserId());
        }
    }

    private void recordEvent(Long orderId, String oldStatus, String newStatus, String note, Long actorId) {
        OrderEvent ev = new OrderEvent();
        ev.setOrderId(orderId);
        ev.setOldStatus(oldStatus);
        ev.setNewStatus(newStatus);
        ev.setNote(note);
        ev.setChangedBy(actorId);
        orderEventRepository.save(ev);
    }

    private OrderDetailView toDetail(Order order) {
        return toDetail(order, false);
    }

    private OrderDetailView toDetail(Order order, boolean includePickupCode) {
        User u = userRepository.findById(order.getUserId()).orElse(null);
        Payment pay = paymentRepository.findTopByOrderIdOrderByCreatedAtDesc(order.getId()).orElse(null);
        List<OrderItemDetail> items = orderItemRepository.findByOrderId(order.getId()).stream()
                .map(i -> new OrderItemDetail(
                        i.getId(), i.getProductId(), i.getProductNameEn(), i.getProductNameTa(),
                        i.getQty(), i.getRemovedQty(), i.getUnitType(), i.getBaseUnitQty(),
                        i.getUnitPrice(), i.getRefundedAmount()))
                .toList();
        List<OrderEventDetail> events = orderEventRepository.findByOrderIdOrderByChangedAtAsc(order.getId()).stream()
                .map(e -> new OrderEventDetail(e.getOldStatus(), e.getNewStatus(), e.getNote(), e.getChangedAt()))
                .toList();
        return new OrderDetailView(
                order.getId(),
                order.getOrderNumber(),
                order.getUserId(),
                u != null ? u.getName() : "User",
                u != null ? u.getGovtIdCode() : "",
                order.getStatus().name(),
                order.getTotal(),
                order.getRefundedAmount(),
                order.getCancelReason(),
                pay != null ? pay.getMode() : activePaymentMode,
                pay != null ? pay.getStatus() : "UNPAID",
                order.getCreatedAt(),
                order.getExpiresAt(),
                order.getUpdatedAt(),
                items,
                events,
                includePickupCode
                        && (order.getStatus() == OrderStatus.RECEIVED
                                || order.getStatus() == OrderStatus.PACKING
                                || order.getStatus() == OrderStatus.READY)
                        ? order.getPickupCodeDisplay()
                        : null
        );
    }
}
