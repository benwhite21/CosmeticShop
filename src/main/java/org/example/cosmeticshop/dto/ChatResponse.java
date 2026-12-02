package org.example.cosmeticshop.dto;

import java.util.List;

public record ChatResponse(String reply, List<RecommendedProductDTO> products) {
    public ChatResponse(String reply) {
        this(reply, List.of());
    }
}