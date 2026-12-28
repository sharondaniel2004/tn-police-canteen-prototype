package com.canteen.order;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/user/checkout")
public class CheckoutController {

    private final StockHoldService stockHoldService;

    public CheckoutController(StockHoldService stockHoldService) {
        this.stockHoldService = stockHoldService;
    }

    @PostMapping("/hold")
    public StockHoldService.HoldOrderView createHold(
            Authentication auth,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        return stockHoldService.createHoldFromCart((Long) auth.getPrincipal(), idempotencyKey);
    }

    @GetMapping("/{orderId}")
    public StockHoldService.HoldOrderView getHold(Authentication auth, @PathVariable Long orderId) {
        return stockHoldService.getActiveHold((Long) auth.getPrincipal(), orderId);
    }

    @PostMapping("/{orderId}/release")
    public Map<String, String> releaseHold(Authentication auth, @PathVariable Long orderId) {
        stockHoldService.releaseHoldByUser((Long) auth.getPrincipal(), orderId);
        return Map.of("message", "Stock hold released.");
    }
}
