package com.example.aggregator.client;

import com.example.aggregator.model.AvailabilityData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Random;

@Slf4j
@Component
public class MockAvailabilityClient {

    private static final int BASE_LATENCY_MS = 100;
    private static final int JITTER_MS = 25;
    private static final double FAILURE_RATE = 0.02;

    private static final Map<String, String> MARKET_WAREHOUSE = Map.of(
            "nl-NL", "Rotterdam, NL", "de-DE", "Hamburg, DE",
            "pl-PL", "Warsaw, PL", "fr-FR", "Paris, FR", "en-GB", "Birmingham, GB");

    private static final Map<String, String> DELIVERY_ESTIMATE = Map.of(
            "nl-NL", "1–2 business days", "de-DE", "1–2 business days",
            "pl-PL", "2–3 business days", "fr-FR", "2–3 business days",
            "en-GB", "3–5 business days");

    private final Random random = new Random();

    public AvailabilityData getAvailability(String productId, String marketCode) {
        simulateLatency(BASE_LATENCY_MS, JITTER_MS);
        simulateFailure("AvailabilityService", FAILURE_RATE);

        int stock = generateStockLevel(productId);
        String wh = MARKET_WAREHOUSE.getOrDefault(marketCode, "Central EU Warehouse");
        String del = stock > 0
                ? DELIVERY_ESTIMATE.getOrDefault(marketCode, "3–5 business days")
                : "Estimated restock in 10–14 business days";

        return new AvailabilityData(stock, wh, del, toStockStatus(stock));
    }

    private int generateStockLevel(String productId) {
        int base = switch (productId) {
            case "P001" -> 45;
            case "P002" -> 3;
            case "P003" -> 0;
            default -> 20;
        };
        return Math.max(0, base + random.nextInt(11) - 5);
    }

    private AvailabilityData.StockStatus toStockStatus(int stock) {
        if (stock == 0) return AvailabilityData.StockStatus.OUT_OF_STOCK;
        if (stock <= 5) return AvailabilityData.StockStatus.LOW_STOCK;
        return AvailabilityData.StockStatus.IN_STOCK;
    }

    private void simulateLatency(int baseMs, int jitterMs) {
        try {
            long latency = baseMs + (long) (random.nextGaussian() * jitterMs);
            Thread.sleep(Math.max(10, latency));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void simulateFailure(String serviceName, double failureRate) {
        if (random.nextDouble() < failureRate) {
            throw new UpstreamServiceException(serviceName + " simulated transient failure");
        }
    }
}
