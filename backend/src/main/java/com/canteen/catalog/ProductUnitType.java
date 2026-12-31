package com.canteen.catalog;

import com.canteen.common.ApiException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;

public enum ProductUnitType {
    UNIT,
    WEIGHT,
    VOLUME;

    public static ProductUnitType parseOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return UNIT;
        }
        return switch (raw.trim().toUpperCase()) {
            case "UNIT" -> UNIT;
            case "WEIGHT" -> WEIGHT;
            case "VOLUME" -> VOLUME;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_UNIT_TYPE",
                    "Unit type must be UNIT, WEIGHT, or VOLUME.");
        };
    }

    public static int defaultMin(ProductUnitType type) {
        return switch (type) {
            case WEIGHT -> 500;
            case VOLUME -> 250;
            case UNIT -> 1;
        };
    }

    public static int defaultStep(ProductUnitType type) {
        return switch (type) {
            case WEIGHT -> 500;
            case VOLUME -> 250;
            case UNIT -> 1;
        };
    }

    public static int defaultMax(ProductUnitType type) {
        return switch (type) {
            case WEIGHT -> 1000;
            case VOLUME -> 1000;
            case UNIT -> 100;
        };
    }

    public static int defaultBaseUnitQty(ProductUnitType type) {
        return switch (type) {
            case WEIGHT, VOLUME -> 1000;
            case UNIT -> 1;
        };
    }

    public static int lowStockThreshold(ProductUnitType type) {
        return switch (type) {
            case WEIGHT, VOLUME -> 1000;
            case UNIT -> 5;
        };
    }

    public static BigDecimal calculateLineTotal(BigDecimal pricePerBaseUnit, int qty, int baseUnitQty) {
        int safeBase = Math.max(1, baseUnitQty);
        return pricePerBaseUnit
                .multiply(BigDecimal.valueOf(qty))
                .divide(BigDecimal.valueOf(safeBase), 2, RoundingMode.HALF_UP);
    }

    public static String formatQty(ProductUnitType type, int qty) {
        if (type == WEIGHT) {
            if (qty >= 1000 && qty % 1000 == 0) return (qty / 1000) + " kg";
            if (qty >= 1000) return BigDecimal.valueOf(qty).divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + " kg";
            return qty + " g";
        }
        if (type == VOLUME) {
            if (qty >= 1000 && qty % 1000 == 0) return (qty / 1000) + " L";
            if (qty >= 1000) return BigDecimal.valueOf(qty).divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + " L";
            return qty + " ml";
        }
        return qty + (qty == 1 ? " unit" : " units");
    }

    public static void validateOrderQty(ProductUnitType type, int qty, int minQty, int stepQty, int maxQty) {
        if (qty < minQty) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QTY_BELOW_MIN",
                    "Minimum quantity is " + formatQty(type, minQty) + ".");
        }
        if (qty > maxQty) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QTY_ABOVE_MAX",
                    "Maximum allowed quantity is " + formatQty(type, maxQty) + ".");
        }
        int safeStep = Math.max(1, stepQty);
        if ((qty - minQty) % safeStep != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "QTY_INVALID_STEP",
                    "Quantity must increase in steps of " + formatQty(type, safeStep) + ".");
        }
    }
}
