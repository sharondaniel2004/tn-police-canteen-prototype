package com.canteen.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record CategoryResponse(
            Long id,
            String nameEn,
            String nameTa,
            int sortOrder,
            boolean active
    ) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getNameEn(), c.getNameTa(), c.getSortOrder(), c.isActive());
        }
    }

    public record ProductResponse(
            Long id,
            Long categoryId,
            String categoryNameEn,
            String categoryNameTa,
            String nameEn,
            String nameTa,
            BigDecimal price,
            String imageUrl,
            int stockQty,
            String unitType,
            int minQty,
            int stepQty,
            int maxQty,
            int baseUnitQty,
            boolean lowStock,
            boolean available,
            Instant updatedAt
    ) {
        public static ProductResponse from(Product p) {
            ProductUnitType unit = p.getUnitTypeEnum();
            boolean isLow = p.getStockQty() > 0
                    && p.getStockQty() <= ProductUnitType.lowStockThreshold(unit);
            return new ProductResponse(
                    p.getId(),
                    p.getCategory().getId(),
                    p.getCategory().getNameEn(),
                    p.getCategory().getNameTa(),
                    p.getNameEn(),
                    p.getNameTa(),
                    p.getPrice(),
                    p.getImageUrl(),
                    p.getStockQty(),
                    unit.name(),
                    p.getMinQty(),
                    p.getStepQty(),
                    p.getMaxQty(),
                    p.getBaseUnitQty(),
                    isLow,
                    p.isAvailable(),
                    p.getUpdatedAt()
            );
        }
    }

    public record UpsertProductRequest(
            @NotNull(message = "Category is required.")
            Long categoryId,
            @NotBlank(message = "English name is required.")
            @Size(max = 120, message = "English name must be 120 characters or fewer.")
            String nameEn,
            @NotBlank(message = "Tamil name is required.")
            @Size(max = 180, message = "Tamil name must be 180 characters or fewer.")
            String nameTa,
            @NotNull(message = "Price is required.")
            @DecimalMin(value = "0.01", message = "Price must be greater than zero.")
            BigDecimal price,
            @NotNull(message = "Stock quantity is required.")
            @Min(value = 0, message = "Stock quantity cannot be negative.")
            Integer stockQty,
            String unitType,
            Integer minQty,
            Integer stepQty,
            Integer maxQty,
            Integer baseUnitQty,
            boolean available
    ) {
        public UpsertProductRequest(
                Long categoryId,
                String nameEn,
                String nameTa,
                BigDecimal price,
                Integer stockQty,
                boolean available
        ) {
            this(categoryId, nameEn, nameTa, price, stockQty, "UNIT", null, null, null, null, available);
        }
    }

    public record AvailabilityRequest(boolean available) {}
}