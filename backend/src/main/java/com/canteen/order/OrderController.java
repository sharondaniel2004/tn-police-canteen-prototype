package com.canteen.order;

import com.canteen.common.QrCodeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderManagementService orderService;
    private final QrCodeService qrCodeService;

    public OrderController(OrderManagementService orderService, QrCodeService qrCodeService) {
        this.orderService = orderService;
        this.qrCodeService = qrCodeService;
    }

    public record PayRequest(
            @NotNull Long orderId,
            @NotBlank String approvalToken,
            String gatewayPaymentId,
            String signature
    ) {}

    public record StaffStatusRequest(@NotBlank String status, String note) {}
    public record RemoveItemRequest(@Min(1) int removeQty) {}
    public record PickupVerifyRequest(String qrPayload, String orderNumber, String pickupCode) {}

    // --- User payment & orders ---
    @PostMapping("/user/payments/pay")
    public OrderManagementService.PayResult pay(
            Authentication auth,
            @Valid @RequestBody PayRequest req,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return orderService.payOrder((Long) auth.getPrincipal(), req.orderId(), req.approvalToken(),
                idempotencyKey, req.gatewayPaymentId(), req.signature());
    }

    @GetMapping("/user/orders")
    public List<OrderManagementService.OrderDetailView> userOrders(Authentication auth) {
        return orderService.listUserOrders((Long) auth.getPrincipal());
    }

    @GetMapping("/user/orders/{id}")
    public OrderManagementService.OrderDetailView userOrder(Authentication auth, @PathVariable Long id) {
        return orderService.getUserOrder((Long) auth.getPrincipal(), id);
    }

    @GetMapping("/user/orders/{id}/pickup-qr")
    public ResponseEntity<byte[]> pickupQr(
            Authentication auth,
            @PathVariable Long id,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "download", required = false, defaultValue = "false") boolean download
    ) {
        var qrInfo = orderService.verifyPickupQrOwnership((Long) auth.getPrincipal(), id, code);
        var builder = ResponseEntity.ok().contentType(MediaType.IMAGE_PNG);
        if (download) {
            builder.header("Content-Disposition", "attachment; filename=\"pickup-qr-" + qrInfo.orderNumber() + ".png\"");
        }
        return builder.body(qrCodeService.generatePng(qrInfo.payload(), 300));
    }

    @PostMapping("/user/orders/{id}/cancel")
    public OrderManagementService.OrderDetailView cancelOrder(Authentication auth, @PathVariable Long id) {
        return orderService.cancelByUser((Long) auth.getPrincipal(), id);
    }

    // --- Staff order board & pickup ---
    @GetMapping("/staff/orders")
    public List<OrderManagementService.OrderDetailView> staffOrders() {
        return orderService.listStaffBoard();
    }

    @PostMapping("/staff/orders/{id}/status")
    public OrderManagementService.OrderDetailView updateStatus(
            Authentication auth,
            @PathVariable Long id,
            @Valid @RequestBody StaffStatusRequest req
    ) {
        OrderStatus target = OrderStatus.valueOf(req.status().trim().toUpperCase());
        return orderService.updateStatusByStaff((Long) auth.getPrincipal(), id, target, req.note());
    }

    @PostMapping("/staff/orders/{id}/items/{itemId}/remove")
    public OrderManagementService.OrderDetailView removeMissingItem(
            Authentication auth,
            @PathVariable Long id,
            @PathVariable Long itemId,
            @Valid @RequestBody RemoveItemRequest req
    ) {
        return orderService.removeMissingItem((Long) auth.getPrincipal(), id, itemId, req.removeQty());
    }

    @PostMapping("/staff/pickup/verify")
    public OrderManagementService.OrderDetailView verifyPickup(@RequestBody PickupVerifyRequest req) {
        return orderService.verifyPickupByStaff(req.qrPayload(), req.orderNumber(), req.pickupCode());
    }
}
