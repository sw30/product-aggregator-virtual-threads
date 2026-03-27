package com.example.aggregator.model;

import java.util.List;
import java.util.Map;

public record CatalogData(
        String productId,
        String name,
        String description,
        String category,
        List<String> imageUrls,
        Map<String, String> specifications,
        String brand,
        String partNumber
) {}
