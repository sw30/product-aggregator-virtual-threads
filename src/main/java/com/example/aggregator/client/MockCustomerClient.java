package com.example.aggregator.client;

import com.example.aggregator.model.CustomerData;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Random;

@Slf4j
@Component
public class MockCustomerClient {

    private static final int BASE_LATENCY_MS = 60;
    private static final int JITTER_MS = 15;
    private static final double FAILURE_RATE = 0.01;

    private static final Map<String, CustomerData> CUSTOMER_DB = Map.of(
            "CUST001", new CustomerData("CUST001", "DEALER", List.of("hydraulics", "drivetrain"), false),
            "PREM001", new CustomerData("PREM001", "DEALER", List.of("hydraulics", "engine-parts", "electrical"), true),
            "WORK001", new CustomerData("WORK001", "WORKSHOP", List.of("maintenance", "filters"), false)
    );

    private final Random random = new Random();

    public CustomerData getCustomer(String customerId) {
        simulateLatency(BASE_LATENCY_MS, JITTER_MS);
        simulateFailure("CustomerService", FAILURE_RATE);

        return CUSTOMER_DB.getOrDefault(customerId,
                new CustomerData(customerId, "RETAIL", List.of(), false));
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
