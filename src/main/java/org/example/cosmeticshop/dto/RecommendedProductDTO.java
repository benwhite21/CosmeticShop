package org.example.cosmeticshop.dto;

import java.math.BigDecimal;

public record RecommendedProductDTO(
        Long id,
        String name,
        BigDecimal price,
        Integer stock,
        String imageUrl,
        String brandName,
        String categoryName,
        String description
) {}
