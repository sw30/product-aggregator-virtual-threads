package com.example.aggregator.model;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PricingInfo(
        String basePrice,
        String finalPrice,
        String discountPercent,
        String currency,
        boolean flashSaleActive,
        String flashSaleLabel
) {
}
