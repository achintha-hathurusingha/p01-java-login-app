package com.devops.store.catalog;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class CatalogDtos {

    private CatalogDtos() {}

    public record CategoryResponse(
            Long id,
            String name,
            String slug,
            String description
    ) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getName(), c.getSlug(), c.getDescription());
        }
    }

    public record ProductResponse(
            Long id,
            String sku,
            String name,
            String description,
            BigDecimal price,
            int stockQuantity,
            String imageUrl,
            boolean active,
            Long categoryId,
            String categoryName,
            String categorySlug
    ) {
        public static ProductResponse from(Product p) {
            return new ProductResponse(
                    p.getId(),
                    p.getSku(),
                    p.getName(),
                    p.getDescription(),
                    p.getPrice(),
                    p.getStockQuantity(),
                    p.getImageUrl(),
                    p.isActive(),
                    p.getCategory().getId(),
                    p.getCategory().getName(),
                    p.getCategory().getSlug()
            );
        }
    }

    public record ProductUpsertRequest(
            @NotBlank @Size(max = 64) String sku,
            @NotBlank @Size(max = 160) String name,
            @NotBlank String description,
            @NotNull @DecimalMin("0.01") BigDecimal price,
            @Min(0) int stockQuantity,
            @Size(max = 500) String imageUrl,
            boolean active,
            @NotNull Long categoryId
    ) {}

    public record StockUpdateRequest(
            @Min(0) int stockQuantity
    ) {}
}
