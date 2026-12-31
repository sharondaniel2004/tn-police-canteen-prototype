package com.canteen.order;

import com.canteen.auth.User;
import com.canteen.auth.UserRepository;
import com.canteen.cart.Cart;
import com.canteen.cart.CartItem;
import com.canteen.cart.CartItemRepository;
import com.canteen.cart.CartRepository;
import com.canteen.catalog.Product;
import com.canteen.catalog.ProductRepository;
import com.canteen.catalog.ProductUnitType;
import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class StockHoldService {

    private static final Logger log = LoggerFactory.getLogger(StockHoldService.class);
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final List<OrderStatus> LIMIT_STATUSES = List.of(
            OrderStatus.PENDING_PAYMENT,
            OrderStatus.RECEIVED,
            OrderStatus.PACKING,
            OrderStatus.READY,
            OrderStatus.COLLECTED
    );

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final StockHoldRepository stockHoldRepository;
    private final OrderEventRepository orderEventRepository;
    private final UserRepository userRepository;
    private final AppSettingService settingService;

    public StockHoldService(
            CartRepository cartRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            StockHoldRepository stockHoldRepository,
            OrderEventRepository orderEventRepository,
            UserRepository userRepository,
            AppSettingService settingService
    ) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.stockHoldRepository = stockHoldRepository;
        this.orderEventRepository = orderEventRepository;
        this.userRepository = userRepository;
        this.settingService = settingService;
    }

    public record HoldItemView(
            Long productId, String nameEn, String nameTa,
            int qty, String unitType, int baseUnitQty, BigDecimal unitPrice
    ) {}

    public record HoldOrderView(
            Long id,
            String orderNumber,
            String status,
            BigDecimal total,
            Instant expiresAt,
            List<HoldItemView> items
    ) {}

    @Transactional
    public HoldOrderView createHoldFromCart(Long userId, String idempotencyKey) {
        releaseExpiredHolds();

        // Idempotency: repeated click returns the same order
        String key = (idempotencyKey == null || idempotencyKey.isBlank())
                ? UUID.randomUUID().toString()
                : idempotencyKey.trim();
        var existing = orderRepository.findByIdempotencyKey(key);
        if (existing.isPresent() && existing.get().getUserId().equals(userId)) {
            return toView(existing.get());
        }

        // Release any older pending hold by this user so cart doesn't double-count
        orderRepository.findTopByUserIdAndStatusOrderByCreatedAtDesc(userId, OrderStatus.PENDING_PAYMENT)
                .ifPresent(old -> releaseHoldInternal(old, OrderStatus.CANCELLED, "Replaced by new checkout"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Please log in."));

        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "CART_EMPTY", "Your cart is empty."));
        String canteenStatus = settingService.getString("canteen_status", "OPEN").toUpperCase();
        if (!"OPEN".equals(canteenStatus)) {
            String note = settingService.getString("canteen_note", "");
            String label = "LUNCH_BREAK".equals(canteenStatus)
                    ? "Canteen is on Lunch Break (1:00 PM - 3:00 PM). Ordering resumes at 3:00 PM."
                    : "Canteen is closed for a Holiday." + (note.isEmpty() ? "" : " " + note);
            throw new ApiException(HttpStatus.CONFLICT, "CANTEEN_CLOSED", label);
        }

        List<CartItem> cartItems = cartItemRepository.findByCartIdOrderByIdAsc(cart.getId());
        if (cartItems.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CART_EMPTY", "Your cart is empty.");
        }

        // Sort by productId to avoid deadlocks when locking multiple rows
        List<CartItem> sorted = cartItems.stream()
                .sorted(Comparator.comparing(CartItem::getProductId))
                .toList();

        BigDecimal total = BigDecimal.ZERO;
        List<LockedLine> lockedLines = new java.util.ArrayList<>();

        for (CartItem ci : sorted) {
            Product locked = productRepository.findByIdForUpdate(ci.getProductId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND",
                            "One of the items in your cart no longer exists."));
            ProductUnitType unit = locked.getUnitTypeEnum();
            if (!locked.isAvailable()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "PRODUCT_UNAVAILABLE",
                        locked.getNameEn() + " is currently unavailable.");
            }
            ProductUnitType.validateOrderQty(unit, ci.getQty(), locked.getMinQty(), locked.getStepQty(), locked.getMaxQty());
            if (locked.getStockQty() < ci.getQty()) {
                throw new ApiException(HttpStatus.CONFLICT, "OUT_OF_STOCK",
                        locked.getNameEn() + " has only "
                                + ProductUnitType.formatQty(unit, locked.getStockQty()) + " left in stock.");
            }
            BigDecimal lineTotal = ProductUnitType.calculateLineTotal(
                    locked.getPrice(), ci.getQty(), locked.getBaseUnitQty());
            total = total.add(lineTotal);
            lockedLines.add(new LockedLine(locked, ci.getQty()));
        }

        // Server-side monthly purchase limit check (from DB settings, not hard-coded)
        BigDecimal monthlyLimit = settingService.getMonthlyLimit(user.getRankCategory());
        Instant monthStart = LocalDate.now(INDIA).withDayOfMonth(1).atStartOfDay(INDIA).toInstant();
        BigDecimal spent = orderRepository.sumMonthlySpend(userId, monthStart, LIMIT_STATUSES);
        BigDecimal remaining = monthlyLimit.subtract(spent);
        if (total.compareTo(remaining) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "LIMIT_EXCEEDED",
                    "Order total ₹" + total + " exceeds your remaining monthly limit of ₹"
                            + remaining.max(BigDecimal.ZERO) + ".");
        }

        int holdMinutes = settingService.getInt("stock_hold_minutes", 5);
        Instant now = Instant.now();
        Instant expiresAt = now.plus(Duration.ofMinutes(holdMinutes));

        Order order = new Order();
        order.setOrderNumber("ORD-" + System.currentTimeMillis() % 1_000_000_000L);
        order.setUserId(userId);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotal(total);
        order.setIdempotencyKey(key);
        order.setExpiresAt(expiresAt);
        order.setUpdatedAt(now);
        order = orderRepository.save(order);

        for (LockedLine line : lockedLines) {
            Product p = line.product();
            p.setStockQty(p.getStockQty() - line.qty());
            productRepository.save(p);

            OrderItem oi = new OrderItem();
            oi.setOrderId(order.getId());
            oi.setProductId(p.getId());
            oi.setProductNameEn(p.getNameEn());
            oi.setProductNameTa(p.getNameTa());
            oi.setQty(line.qty());
            oi.setUnitType(p.getUnitType());
            oi.setBaseUnitQty(p.getBaseUnitQty());
            oi.setUnitPrice(p.getPrice());
            orderItemRepository.save(oi);

            StockHold hold = new StockHold();
            hold.setOrderId(order.getId());
            hold.setUserId(userId);
            hold.setProductId(p.getId());
            hold.setQty(line.qty());
            hold.setExpiresAt(expiresAt);
            hold.setReleased(false);
            stockHoldRepository.save(hold);
        }

        recordEvent(order.getId(), null, OrderStatus.PENDING_PAYMENT.name(), "Stock held for " + holdMinutes + " minutes", userId);
        return toView(order);
    }

    @Transactional
    public HoldOrderView getActiveHold(Long userId, Long orderId) {
        releaseExpiredHolds();
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        return toView(order);
    }

    @Transactional
    public void releaseHoldByUser(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found."));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return;
        }
        releaseHoldInternal(order, OrderStatus.CANCELLED, "Released by user before payment");
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void releaseExpiredHolds() {
        List<StockHold> expired = stockHoldRepository.findByReleasedFalseAndExpiresAtBefore(Instant.now());
        if (expired.isEmpty()) {
            return;
        }
        expired.stream()
                .map(StockHold::getOrderId)
                .distinct()
                .forEach(orderId -> orderRepository.findById(orderId).ifPresent(order -> {
                    if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                        releaseHoldInternal(order, OrderStatus.EXPIRED, "Stock hold expired before payment");
                        log.info("Released expired stock hold for order {}", order.getOrderNumber());
                    }
                }));
    }

    private void releaseHoldInternal(Order order, OrderStatus newStatus, String reason) {
        List<StockHold> holds = stockHoldRepository.findByOrderIdAndReleasedFalse(order.getId());
        holds.sort(Comparator.comparing(StockHold::getProductId));
        for (StockHold hold : holds) {
            productRepository.findByIdForUpdate(hold.getProductId()).ifPresent(p -> {
                p.setStockQty(p.getStockQty() + hold.getQty());
                productRepository.save(p);
            });
            hold.setReleased(true);
            stockHoldRepository.save(hold);
        }
        String oldStatus = order.getStatus().name();
        order.setStatus(newStatus);
        order.setCancelReason(reason);
        order.setUpdatedAt(Instant.now());
        orderRepository.save(order);
        recordEvent(order.getId(), oldStatus, newStatus.name(), reason, order.getUserId());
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

    private HoldOrderView toView(Order order) {
        List<HoldItemView> items = orderItemRepository.findByOrderId(order.getId()).stream()
                .map(i -> new HoldItemView(
                        i.getProductId(), i.getProductNameEn(), i.getProductNameTa(),
                        i.getQty(), i.getUnitType(), i.getBaseUnitQty(), i.getUnitPrice()))
                .toList();
        return new HoldOrderView(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getTotal(),
                order.getExpiresAt(),
                items
        );
    }

    private record LockedLine(Product product, int qty) {}
}
