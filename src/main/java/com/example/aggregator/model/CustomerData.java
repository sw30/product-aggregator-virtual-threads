package com.example.aggregator.model;

import java.util.List;

public record CustomerData(
        String customerId,
        String segment,
        List<String> preferences,
        boolean isPremium
) {}
