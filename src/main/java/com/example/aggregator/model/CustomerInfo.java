package com.example.aggregator.model;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CustomerInfo(
        String customerId,
        String segment,
        boolean isPremium
) {
}
