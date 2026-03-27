package com.example.aggregator.service;

import com.example.aggregator.client.MockCustomerClient;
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
public class CustomerEnricher implements ProductEnricher {

    private final MockCustomerClient customerClient;

    @Override
    public CompletableFuture<Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>> fetch(AggregationRequest request, Executor executor) {
        if (request.customerId() == null || request.customerId().isBlank()) {
            return CompletableFuture.completedFuture(builder -> builder.customerStatus("ANONYMOUS"));
        }

        return CompletableFuture.supplyAsync(() -> getCustomerWithResilience(request), executor)
                .orTimeout(400, TimeUnit.MILLISECONDS)
                .thenApply(customerData -> (Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>) builder ->
                        builder.customer(mapToCustomerInfo(customerData)).customerStatus("OK"))
                .exceptionally(ex -> {
                    log.warn("CustomerService failed: {}", ex.getMessage());
                    return builder -> builder.customerStatus("UNAVAILABLE");
                });
    }

    @CircuitBreaker(name = "customerService")
    @Retry(name = "customerService")
    private CustomerData getCustomerWithResilience(AggregationRequest req) {
        return customerClient.getCustomer(req.customerId());
    }

    private CustomerInfo mapToCustomerInfo(CustomerData data) {
        if (data == null) return null;
        return new CustomerInfo(
                data.customerId(),
                data.segment(),
                data.isPremium()
        );
    }
}
