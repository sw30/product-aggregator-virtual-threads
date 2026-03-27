package com.example.aggregator.controller;

import com.example.aggregator.model.AggregatedProductResponse;
import com.example.aggregator.service.ProductAggregatorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductAggregatorService aggregatorService;

    @GetMapping("/{productId}")
    public AggregatedProductResponse getProduct(
            @PathVariable String productId,
            @RequestParam(defaultValue = "en-GB") String market,
            @RequestParam(required = false) String customerId) {

        log.info("GET /api/v1/products/{} market={} customer={}", productId, market, customerId);

        return aggregatorService.aggregate(productId, market, customerId);
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "service", "product-aggregator");
    }
}
