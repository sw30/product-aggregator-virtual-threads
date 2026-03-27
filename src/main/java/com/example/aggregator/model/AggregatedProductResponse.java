package com.example.aggregator.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import lombok.Builder;
import java.util.List;
import java.util.Map;

@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AggregatedProductResponse(

        String productId,
        String name,
        String description,
        String category,
        List<String> imageUrls,
        Map<String, String> specifications,
        String brand,
        String partNumber,


        String marketCode,
        String language,


        PricingInfo pricing,
        String pricingStatus,


        AvailabilityInfo availability,
        String availabilityStatus,


        CustomerInfo customer,
        String customerStatus
) {
}
