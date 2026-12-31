package com.canteen.order;

import com.canteen.auth.UserRepository;
import com.canteen.card.CardApproval;
import com.canteen.card.CardApprovalRepository;
import com.canteen.cart.CartService;
import com.canteen.catalog.ProductRepository;
import com.canteen.common.ApiException;
import com.canteen.common.AppSettingService;
import com.canteen.common.HashUtil;
import com.canteen.payment.MockPaymentGateway;
import com.canteen.payment.PaymentRepository;
import com.canteen.payment.PaymentWebhookEventRepository;
import com.canteen.payment.RazorpayTestPaymentGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderManagementServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OrderItemRepository orderItemRepository;
    @Mock private StockHoldRepository stockHoldRepository;
    @Mock private OrderEventRepository orderEventRepository;
    @Mock private CardApprovalRepository cardApprovalRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentWebhookEventRepository webhookEventRepository;
    @Mock private ProductRepository productRepository;
    @Mock private UserRepository userRepository;
    @Mock private CartService cartService;
    @Mock private AppSettingService settingService;

    private OrderManagementService service;

    @BeforeEach
    void setUp() {
        service = new OrderManagementService(
                orderRepository, orderItemRepository, stockHoldRepository, orderEventRepository,
                cardApprovalRepository, paymentRepository, webhookEventRepository, productRepository,
                userRepository, cartService, settingService,
                new MockPaymentGateway(), new RazorpayTestPaymentGateway("", ""), "MOCK"
        );
    }

    @Test
    void invalidStatusTransitionIsRejected() {
        Order order = new Order();
        order.setStatus(OrderStatus.RECEIVED);
        order.setUserId(1L);
        order.setTotal(new BigDecimal("100.00"));

        when(orderRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(order));

        // Cannot jump straight from RECEIVED to COLLECTED
        ApiException ex = assertThrows(ApiException.class,
                () -> service.updateStatusByStaff(99L, 5L, OrderStatus.COLLECTED, "skip"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("INVALID_TRANSITION", ex.getCode());
    }

    @Test
    void usedCardApprovalCannotPayAgain() {
        Order order = new Order();
        order.setUserId(1L);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotal(new BigDecimal("100.00"));
        order.setExpiresAt(Instant.now().plusSeconds(300));

        CardApproval used = new CardApproval();
        used.setUserId(1L);
        used.setOrderId(5L);
        used.setTokenHash(HashUtil.sha256Hex("tok-1"));
        used.setExpiresAt(Instant.now().plusSeconds(300));
        used.setUsedAt(Instant.now().minusSeconds(10));

        when(paymentRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(orderRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(order));
        when(cardApprovalRepository.findByTokenHash(HashUtil.sha256Hex("tok-1"))).thenReturn(Optional.of(used));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.payOrder(1L, 5L, "tok-1", "k1", null, null));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        assertEquals("CARD_APPROVAL_USED", ex.getCode());
    }

    @Test
    void failedMockPaymentThrowsAndDoesNotAdvanceOrder() {
        Order order = new Order();
        order.setUserId(1L);
        order.setOrderNumber("ORD-123");
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setTotal(new BigDecimal("100.00"));
        order.setExpiresAt(Instant.now().plusSeconds(300));

        CardApproval approval = new CardApproval();
        approval.setUserId(1L);
        approval.setOrderId(5L);
        approval.setTokenHash(HashUtil.sha256Hex("tok-2"));
        approval.setExpiresAt(Instant.now().plusSeconds(300));

        when(paymentRepository.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(orderRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(order));
        when(cardApprovalRepository.findByTokenHash(HashUtil.sha256Hex("tok-2"))).thenReturn(Optional.of(approval));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.payOrder(1L, 5L, "tok-2", "k2", null, "SIMULATE_FAIL"));
        assertEquals(HttpStatus.PAYMENT_REQUIRED, ex.getStatus());
        assertEquals(OrderStatus.PENDING_PAYMENT, order.getStatus());
    }

    @Test
    void duplicateWebhookEventIsIgnored() {
        when(webhookEventRepository.existsByEventId("evt_123")).thenReturn(true);
        assertEquals("DUPLICATE_IGNORED", service.processWebhookIdempotent("evt_123", "RAZORPAY_TEST", "{}"));
    }

    @Test
    void manualPickupAcceptsOrderNumberWithoutOrdPrefix() {
        Order order = new Order();
        order.setUserId(1L);
        order.setOrderNumber("ORD-392227367");
        order.setStatus(OrderStatus.READY);
        order.setTotal(new BigDecimal("467.00"));
        order.setPickupCodeHash(HashUtil.sha256Hex("572505"));

        when(orderRepository.findByOrderNumberIgnoreCase("392227367")).thenReturn(Optional.empty());
        when(orderRepository.findByOrderNumberIgnoreCase("ORD-392227367")).thenReturn(Optional.of(order));

        var result = service.verifyPickupByStaff(null, "392227367", "572505");
        assertEquals("ORD-392227367", result.orderNumber());
    }

    @Test
    void readyDeadlineSkipsLunchBreak() {
        var cs = new com.canteen.common.CanteenStatusService(settingService);
        // 12:30 PM IST -> 30 min before 1 PM lunch, skips 1-3 PM, remaining 90 min -> 4:30 PM IST
        var start = java.time.ZonedDateTime.of(2026, 12, 30, 12, 30, 0, 0,
                java.time.ZoneId.of("Asia/Kolkata")).toInstant();
        var expected = java.time.ZonedDateTime.of(2026, 12, 30, 16, 30, 0, 0,
                java.time.ZoneId.of("Asia/Kolkata")).toInstant();
        assertEquals(expected, cs.calculateReadyDeadline(start, 2));
    }
}
