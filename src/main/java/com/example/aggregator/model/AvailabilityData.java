package com.example.aggregator.model;

public record AvailabilityData(
        int stockLevel,
        String warehouseLocation,
        String expectedDelivery,
        StockStatus stockStatus
) {
    public enum StockStatus { IN_STOCK, LOW_STOCK, OUT_OF_STOCK }
}
