package com.example.aggregator.service;

import com.example.aggregator.client.MockAvailabilityClient;
import com.example.aggregator.model.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Slf4j
@Component
@RequiredArgsConstructor
public class AvailabilityEnricher implements ProductEnricher {

    private final MockAvailabilityClient availabilityClient;

    @Override
    public CompletableFuture<Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>> fetch(AggregationRequest request, Executor executor) {
        return CompletableFuture.supplyAsync(() -> getAvailabilityWithResilience(request), executor)
                .orTimeout(600, TimeUnit.MILLISECONDS)
                .thenApply(availData -> (Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>) builder ->
                        builder.availability(mapToAvailabilityInfo(availData)).availabilityStatus("OK"))
                .exceptionally(ex -> {
                    log.warn("AvailabilityService failed: {}", ex.getMessage());
                    return builder -> builder.availabilityStatus("UNAVAILABLE");
                });
    }

    @CircuitBreaker(name = "availabilityService")
    @Retry(name = "availabilityService")
    private AvailabilityData getAvailabilityWithResilience(AggregationRequest req) {
        return availabilityClient.getAvailability(req.productId(), req.marketCode());
    }

    private AvailabilityInfo mapToAvailabilityInfo(AvailabilityData data) {
        if (data == null) return null;
        return new AvailabilityInfo(
                data.stockLevel(),
                data.warehouseLocation(),
                data.expectedDelivery(),
                data.stockStatus().name()
        );
    }
}
