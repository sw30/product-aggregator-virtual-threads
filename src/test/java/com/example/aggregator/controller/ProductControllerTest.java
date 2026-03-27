package com.example.aggregator.controller;

import com.example.aggregator.client.ProductNotFoundException;
import com.example.aggregator.client.UpstreamServiceException;
import com.example.aggregator.model.*;
import com.example.aggregator.service.ProductAggregatorService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    ProductAggregatorService aggregatorService;

    private static final AggregatedProductResponse FULL_RESPONSE =
            AggregatedProductResponse.builder()
                    .productId("P001")
                    .name("Hydraulic Pump Assembly")
                    .description("High quality pump")
                    .category("Hydraulics")
                    .brand("AgroTech")
                    .partNumber("AT-P001-EU")
                    .imageUrls(List.of("https://cdn.example.com/P001/main.jpg"))
                    .specifications(Map.of("weight_kg", "4.2"))
                    .marketCode("nl-NL")
                    .language("NL")
                    .pricingStatus("OK")
                    .pricing(new PricingInfo(
                            "€ 149,99", "€ 149,99", null, "EUR", false, null))
                    .availabilityStatus("OK")
                    .availability(new AvailabilityInfo(
                            10, "Rotterdam, NL", "1–2 business days", "IN_STOCK"))
                    .customerStatus("ANONYMOUS")
                    .build();

    @Test
    @DisplayName("GET /api/v1/products/P001 returns 200 with aggregated response")
    void getProduct_returns200() throws Exception {
        when(aggregatorService.aggregate(eq("P001"), eq("nl-NL"), isNull()))
                .thenReturn(FULL_RESPONSE);

        mockMvc.perform(get("/api/v1/products/P001?market=nl-NL")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value("P001"))
                .andExpect(jsonPath("$.pricingStatus").value("OK"))
                .andExpect(jsonPath("$.availabilityStatus").value("OK"))
                .andExpect(jsonPath("$.customerStatus").value("ANONYMOUS"));
    }

    @Test
    @DisplayName("GET with customerId passes it to aggregator service")
    void getProduct_withCustomerId_passedToService() throws Exception {
        when(aggregatorService.aggregate(eq("P001"), eq("nl-NL"), eq("CUST001")))
                .thenReturn(FULL_RESPONSE);

        mockMvc.perform(get("/api/v1/products/P001?market=nl-NL&customerId=CUST001"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("ProductNotFoundException → 404")
    void productNotFound_returns404() throws Exception {
        when(aggregatorService.aggregate(eq("X999"), any(), any()))
                .thenThrow(new ProductNotFoundException("Product not found: X999"));

        mockMvc.perform(get("/api/v1/products/X999?market=nl-NL"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Product not found: X999"));
    }

    @Test
    @DisplayName("Catalog service failure → 503")
    void catalogFailure_returns503() throws Exception {
        when(aggregatorService.aggregate(eq("P001"), any(), any()))
                .thenThrow(new UpstreamServiceException("CatalogService unreachable"));

        mockMvc.perform(get("/api/v1/products/P001?market=nl-NL"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("Product information temporarily unavailable"));
    }

    @Test
    @DisplayName("GET /api/v1/products/health returns UP")
    void healthEndpoint_returnsUp() throws Exception {
        mockMvc.perform(get("/api/v1/products/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Default market is en-GB when market param omitted")
    void defaultMarket_isEnGb() throws Exception {
        when(aggregatorService.aggregate(eq("P001"), eq("en-GB"), isNull()))
                .thenReturn(FULL_RESPONSE);

        mockMvc.perform(get("/api/v1/products/P001"))
                .andExpect(status().isOk());
    }
}
