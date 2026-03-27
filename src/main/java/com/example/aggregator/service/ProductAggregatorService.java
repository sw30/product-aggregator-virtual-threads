package com.example.aggregator.service;

import com.example.aggregator.client.MockCatalogClient;
import com.example.aggregator.mapper.ProductMapper;
import com.example.aggregator.model.AggregatedProductResponse;
import com.example.aggregator.model.CatalogData;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.*;
import java.util.function.Consumer;


@Slf4j
@Service
@RequiredArgsConstructor
public class ProductAggregatorService {

    private static final int CATALOG_TIMEOUT_MS = 500;

    private final MockCatalogClient catalogClient;
    private final ProductMapper productMapper;
    private final List<ProductEnricher> enrichers;

    public AggregatedProductResponse aggregate(String productId, String marketCode, String customerId) {
        log.info("Aggregating product={} market={} customer={}", productId, marketCode, customerId);

        var request = new AggregationRequest(productId, marketCode, customerId);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var catalogFuture = fetchCatalog(request, executor);
            var enricherFutures = fetchEnrichers(request, executor);

            CatalogData catalog = awaitCatalog(catalogFuture);
            var builder = initializeBuilder(catalog, marketCode);

            awaitAndApplyEnrichers(enricherFutures, builder);

            return builder.build();
        }
    }

    private CompletableFuture<CatalogData> fetchCatalog(AggregationRequest request, Executor executor) {
        return CompletableFuture.supplyAsync(() -> getProductWithResilience(request), executor)
                .orTimeout(CATALOG_TIMEOUT_MS, TimeUnit.MILLISECONDS);
    }

    private List<CompletableFuture<Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>>> fetchEnrichers(
            AggregationRequest request, Executor executor) {
        return enrichers.stream()
                .map(enricher -> enricher.fetch(request, executor))
                .toList();
    }

    private CatalogData awaitCatalog(CompletableFuture<CatalogData> catalogFuture) {
        try {
            return catalogFuture.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof TimeoutException) {
                throw new UpstreamTimeoutException("CatalogService timed out");
            }
            throw (e.getCause() instanceof RuntimeException re) ? re
                    : new RuntimeException("CatalogService failed", e.getCause());
        }
    }

    private AggregatedProductResponse.AggregatedProductResponseBuilder initializeBuilder(CatalogData catalog, String marketCode) {
        return AggregatedProductResponse.builder()
                .productId(catalog.productId())
                .name(catalog.name())
                .description(catalog.description())
                .category(catalog.category())
                .brand(catalog.brand())
                .partNumber(catalog.partNumber())
                .imageUrls(catalog.imageUrls())
                .specifications(catalog.specifications())
                .marketCode(marketCode)
                .language(productMapper.extractLanguage(marketCode));
    }

    private void awaitAndApplyEnrichers(
            List<CompletableFuture<Consumer<AggregatedProductResponse.AggregatedProductResponseBuilder>>> futures,
            AggregatedProductResponse.AggregatedProductResponseBuilder builder) {
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        for (var future : futures) {
            future.join().accept(builder);
        }
    }

    @CircuitBreaker(name = "catalogService")
    @Retry(name = "catalogService")
    private CatalogData getProductWithResilience(AggregationRequest req) {
        return catalogClient.getProduct(req.productId(), req.marketCode());
    }
}
