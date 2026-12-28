package com.canteen.payment;

import java.math.BigDecimal;

public interface PaymentGateway {
    String mode();
    GatewayOrderResult createOrder(String orderNumber, BigDecimal amount);
    GatewayVerifyResult verifyPayment(String gatewayOrderId, String gatewayPaymentId, String signature);
    String refund(String gatewayPaymentId, BigDecimal amount, String reason);

    record GatewayOrderResult(String gatewayOrderId, BigDecimal amount, String currency) {}
    record GatewayVerifyResult(boolean verified, String gatewayPaymentId) {}
}
