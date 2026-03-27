package com.example.aggregator.model;

import java.math.BigDecimal;

public record PricingData(
        BigDecimal basePrice,
        BigDecimal finalPrice,
        BigDecimal discountPercent,
        String currency,
        boolean flashSaleActive,
        String flashSaleLabel
) {}
