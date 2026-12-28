package com.canteen.payment;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class MockPaymentGateway implements PaymentGateway {

    @Override
    public String mode() {
        return "MOCK";
    }

    @Override
    public GatewayOrderResult createOrder(String orderNumber, BigDecimal amount) {
        return new GatewayOrderResult("mock_ord_" + UUID.randomUUID().toString().substring(0, 12), amount, "INR");
    }

    @Override
    public GatewayVerifyResult verifyPayment(String gatewayOrderId, String gatewayPaymentId, String signature) {
        // Explicit fail simulation hook for testing failed payments
        if ("SIMULATE_FAIL".equalsIgnoreCase(signature)) {
            return new GatewayVerifyResult(false, null);
        }
        String payId = (gatewayPaymentId == null || gatewayPaymentId.isBlank())
                ? "mock_pay_" + UUID.randomUUID().toString().substring(0, 12)
                : gatewayPaymentId;
        return new GatewayVerifyResult(true, payId);
    }

    @Override
    public String refund(String gatewayPaymentId, BigDecimal amount, String reason) {
        return "mock_rfnd_" + UUID.randomUUID().toString().substring(0, 12);
    }
}
