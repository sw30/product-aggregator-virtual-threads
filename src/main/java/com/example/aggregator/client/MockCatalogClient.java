package com.example.aggregator.client;

import com.example.aggregator.model.CatalogData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Random;

@Slf4j
@Component
public class MockCatalogClient {

    private static final int BASE_LATENCY_MS = 50;
    private static final int JITTER_MS = 15;
    private static final double FAILURE_RATE = 0.001;

    private final Random random = new Random();

    public CatalogData getProduct(String productId, String language) {
        simulateLatency(BASE_LATENCY_MS, JITTER_MS);
        simulateFailure("CatalogService", FAILURE_RATE);

        if (productId == null || productId.isBlank()) {
            throw new ProductNotFoundException("Product ID must not be blank");
        }
        if (productId.toUpperCase().startsWith("X")) {
            throw new ProductNotFoundException("Product not found: " + productId);
        }

        return buildMockProduct(productId, language);
    }

    private CatalogData buildMockProduct(String productId, String language) {
        String lang = language != null ? language.split("-")[0] : "en";

        Map<String, Map<String, String>> names = Map.of(
                "en", Map.of("P001", "Hydraulic Pump Assembly", "P002", "Tractor PTO Shaft", "DEFAULT", "Agricultural Part " + productId),
                "nl", Map.of("P001", "Hydraulische Pompassemblage", "P002", "Tractor aftakas", "DEFAULT", "Agrarisch onderdeel " + productId),
                "de", Map.of("P001", "Hydraulikpumpen-Baugruppe", "P002", "Traktor-Zapfwelle", "DEFAULT", "Landmaschinen-Teil " + productId),
                "pl", Map.of("P001", "Zespół pompy hydraulicznej", "P002", "Wał odbioru mocy ciągnika", "DEFAULT", "Część rolnicza " + productId)
        );

        Map<String, String> langNames = names.getOrDefault(lang, names.get("en"));
        String name = langNames.getOrDefault(productId, langNames.get("DEFAULT"));

        return new CatalogData(
                productId,
                name,
                "High-quality OEM replacement part. Compatible with major European tractor models (2005–present).",
                "Hydraulics & Drivetrain",
                List.of(
                        "https://cdn.example.com/parts/" + productId + "/main.jpg",
                        "https://cdn.example.com/parts/" + productId + "/detail.jpg"
                ),
                Map.of("weight_kg", "4.2", "material", "Cast Iron", "certification", "CE", "warranty_months", "24"),
                "AgroTech",
                "AT-" + productId + "-EU"
        );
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
