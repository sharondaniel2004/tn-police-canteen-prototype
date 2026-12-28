package com.canteen.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/**
 * RAZORPAY_TEST gateway adapter. Uses HMAC-SHA256 signature verification with your
 * own test keys from application-local.yml. Never hard-codes real keys.
 */
@Component
public class RazorpayTestPaymentGateway implements PaymentGateway {

    private final String keySecret;
    private final String webhookSecret;

    public RazorpayTestPaymentGateway(
            @Value("${app.razorpay.key-secret:}") String keySecret,
            @Value("${app.razorpay.webhook-secret:}") String webhookSecret
    ) {
        this.keySecret = keySecret;
        this.webhookSecret = webhookSecret;
    }

    @Override
    public String mode() {
        return "RAZORPAY_TEST";
    }

    @Override
    public GatewayOrderResult createOrder(String orderNumber, BigDecimal amount) {
        // In a live Razorpay integration, call POST https://api.razorpay.com/v1/orders here.
        return new GatewayOrderResult("rzp_test_ord_" + UUID.randomUUID().toString().substring(0, 12), amount, "INR");
    }

    @Override
    public GatewayVerifyResult verifyPayment(String gatewayOrderId, String gatewayPaymentId, String signature) {
        if (keySecret == null || keySecret.isBlank() || signature == null || gatewayPaymentId == null) {
            return new GatewayVerifyResult(false, null);
        }
        String payload = gatewayOrderId + "|" + gatewayPaymentId;
        String expected = hmacSha256Hex(payload, keySecret);
        boolean ok = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
        return new GatewayVerifyResult(ok, ok ? gatewayPaymentId : null);
    }

    public boolean verifyWebhookSignature(String rawBody, String signatureHeader) {
        if (webhookSecret == null || webhookSecret.isBlank() || signatureHeader == null) {
            return false;
        }
        String expected = hmacSha256Hex(rawBody, webhookSecret);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String refund(String gatewayPaymentId, BigDecimal amount, String reason) {
        return "rzp_test_rfnd_" + UUID.randomUUID().toString().substring(0, 12);
    }

    private String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 failed", e);
        }
    }
}
