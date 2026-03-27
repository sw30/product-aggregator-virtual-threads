package com.example.aggregator.service;

import com.example.aggregator.client.MockPricingClient;
import com.example.aggregator.model.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Slf4j
@Component
@RequiredArgsConstructor
public class PricingEnricher implements ProductEnricher {

    private final MockPricingClient pricingClient;
    private static final int TIMEOUT = 500;

    @Override
    public CompletableFuture<Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>> fetch(AggregationRequest request, Executor executor) {
        return CompletableFuture.supplyAsync(() -> getPriceWithResilience(request), executor)
                .orTimeout(TIMEOUT, TimeUnit.MILLISECONDS)
                .thenApply(priceData -> (Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>) builder ->
                        builder.pricing(mapToPricingInfo(priceData)).pricingStatus("OK"))
                .exceptionally(ex -> {
                    log.warn("PricingService failed: {}", ex.getMessage());
                    return builder -> builder.pricingStatus("UNAVAILABLE");
                });
    }

    @CircuitBreaker(name = "pricingService")
    @Retry(name = "pricingService")
    private PricingData getPriceWithResilience(AggregationRequest req) {
        return pricingClient.getPrice(req.productId(), req.marketCode(), req.customerId());
    }

    private PricingInfo mapToPricingInfo(PricingData data) {
        if (data == null) return null;
        return new PricingInfo(
                data.basePrice().toString(),
                data.finalPrice().toString(),
                data.discountPercent().compareTo(BigDecimal.ZERO) > 0
                        ? data.discountPercent().stripTrailingZeros().toPlainString() + "%"
                        : null,
                data.currency(),
                data.flashSaleActive(),
                data.flashSaleLabel()
        );
    }
}
