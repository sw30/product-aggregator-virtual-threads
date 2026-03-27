package com.example.aggregator.client;

import com.example.aggregator.model.PricingData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Map;
import java.util.Random;

@Slf4j
@Component
public class MockPricingClient {

    private static final int BASE_LATENCY_MS = 80;
    private static final int JITTER_MS = 20;
    private static final double FAILURE_RATE = 0.005;
    private static final long FLASH_SALE_WINDOW_SECONDS = 180;
    private static final double FLASH_SALE_PROBABILITY = 0.30;

    private static final Map<String, String> MARKET_CURRENCY = Map.of(
            "nl-NL", "EUR", "de-DE", "EUR", "pl-PL", "PLN", "fr-FR", "EUR", "en-GB", "GBP");
    private static final Map<String, BigDecimal> BASE_PRICES = Map.of(
            "P001", new BigDecimal("149.99"),
            "P002", new BigDecimal("89.50"),
            "P003", new BigDecimal("34.75"));

    private final Random random = new Random();

    public PricingData getPrice(String productId, String marketCode, String customerId) {
        simulateLatency(BASE_LATENCY_MS, JITTER_MS);
        simulateFailure("PricingService", FAILURE_RATE);

        String currency = MARKET_CURRENCY.getOrDefault(marketCode, "EUR");
        BigDecimal basePrice = applyMarketMultiplier(
                BASE_PRICES.getOrDefault(productId, new BigDecimal("59.99")), currency);

        BigDecimal discountPercent = BigDecimal.ZERO;
        if (customerId != null && customerId.startsWith("PREM")) {
            discountPercent = new BigDecimal("10.00");
        }

        FlashSaleInfo flashSale = resolveFlashSale(productId, marketCode);
        if (flashSale.active() && discountPercent.compareTo(flashSale.discountPercent()) < 0) {
            discountPercent = flashSale.discountPercent();
        }

        BigDecimal finalPrice = basePrice
                .multiply(BigDecimal.ONE.subtract(
                        discountPercent.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)))
                .setScale(2, RoundingMode.HALF_UP);

        return new PricingData(
                basePrice, finalPrice, discountPercent, currency,
                flashSale.active(),
                flashSale.active() ? flashSale.label() : null
        );
    }

    private FlashSaleInfo resolveFlashSale(String productId, String marketCode) {
        long bucket = Instant.now().getEpochSecond() / FLASH_SALE_WINDOW_SECONDS;
        long seed = (productId + marketCode + bucket).hashCode();
        Random windowRng = new Random(seed);

        if (windowRng.nextDouble() >= FLASH_SALE_PROBABILITY) {
            return new FlashSaleInfo(false, BigDecimal.ZERO, null);
        }
        int[] discounts = {15, 20};
        BigDecimal discount = new BigDecimal(discounts[windowRng.nextInt(discounts.length)]);
        return new FlashSaleInfo(true, discount, "Flash Sale – " + discount.intValue() + "% off!");
    }

    private BigDecimal applyMarketMultiplier(BigDecimal eurPrice, String currency) {
        return switch (currency) {
            case "PLN" -> eurPrice.multiply(new BigDecimal("4.30")).setScale(2, RoundingMode.HALF_UP);
            case "GBP" -> eurPrice.multiply(new BigDecimal("0.86")).setScale(2, RoundingMode.HALF_UP);
            default -> eurPrice;
        };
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

    private record FlashSaleInfo(boolean active, BigDecimal discountPercent, String label) {
    }
}
