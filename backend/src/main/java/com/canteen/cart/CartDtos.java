package com.canteen.cart;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public final class CartDtos {

    private CartDtos() {
    }

    public record CartItemRequest(
            @NotNull(message = "Product is required.")
            Long productId,
            @NotNull(message = "Quantity is required.")
            @Min(value = 1, message = "Quantity must be at least 1.")
            Integer qty
    ) {}

    public record CartItemView(
            Long productId,
            String nameEn,
            String nameTa,
            String imageUrl,
            BigDecimal unitPrice,
            int qty,
            String unitType,
            int minQty,
            int stepQty,
            int maxQty,
            int baseUnitQty,
            BigDecimal lineTotal,
            int stockQty,
            boolean lowStock,
            boolean available
    ) {}

    public record CartView(
            List<CartItemView> items,
            int totalQty,
            BigDecimal subtotal,
            BigDecimal monthlyLimit,
            BigDecimal monthlySpent,
            BigDecimal remainingLimit,
            boolean withinLimit,
            boolean stockOk
    ) {}
}
