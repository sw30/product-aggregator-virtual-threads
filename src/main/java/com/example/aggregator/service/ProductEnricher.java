package com.example.aggregator.service;

import com.example.aggregator.model.AggregatedProductResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

public interface ProductEnricher {
    CompletableFuture<Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>> fetch(AggregationRequest request, Executor executor);
}
