package com.canteen.payment;

import com.canteen.order.OrderManagementService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payments/webhook")
public class PaymentWebhookController {

    private final OrderManagementService orderService;
    private final RazorpayTestPaymentGateway razorpayGateway;

    public PaymentWebhookController(
            OrderManagementService orderService,
            RazorpayTestPaymentGateway razorpayGateway
    ) {
        this.orderService = orderService;
        this.razorpayGateway = razorpayGateway;
    }

    @PostMapping("/razorpay")
    public ResponseEntity<Map<String, String>> razorpayWebhook(
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestBody String rawBody
    ) {
        if (!razorpayGateway.verifyWebhookSignature(rawBody, signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("code", "INVALID_SIGNATURE", "message", "Webhook signature verification failed."));
        }
        String result = orderService.processWebhookIdempotent(
                eventId != null ? eventId : String.valueOf(rawBody.hashCode()),
                "RAZORPAY_TEST",
                rawBody
        );
        return ResponseEntity.ok(Map.of("status", result));
    }
}
