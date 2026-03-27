package com.example.aggregator.model;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AvailabilityInfo(
        int stockLevel,
        String warehouseLocation,
        String expectedDelivery,
        String stockStatus
) {
}
