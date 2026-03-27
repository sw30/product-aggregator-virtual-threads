package com.example.aggregator.service;

import com.example.aggregator.mapper.ProductMapper;
import com.example.aggregator.client.*;
import com.example.aggregator.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductAggregatorServiceTest {

    @Mock MockCatalogClient      catalogClient;
    @Mock MockPricingClient      pricingClient;
    @Mock MockAvailabilityClient availabilityClient;
    @Mock MockCustomerClient     customerClient;

    ProductMapper productMapper = Mappers.getMapper(ProductMapper.class);

    ProductAggregatorService service;

    private static final CatalogData CATALOG = new CatalogData(
            "P001", "Hydraulic Pump Assembly", "High quality pump",
            "Hydraulics", List.of("https://cdn.example.com/P001/main.jpg"),
            Map.of("weight_kg", "4.2"), "AgroTech", "AT-P001-EU"
    );

    private static final PricingData PRICING = new PricingData(
            new BigDecimal("149.99"), new BigDecimal("149.99"),
            BigDecimal.ZERO, "EUR", false, null
    );

    private static final AvailabilityData AVAILABILITY = new AvailabilityData(
            10, "Rotterdam, NL", "1–2 business days",
            AvailabilityData.StockStatus.IN_STOCK
    );

    private static final CustomerData CUSTOMER = new CustomerData(
            "CUST001", "DEALER", List.of("hydraulics"), false
    );

    @BeforeEach
    void setUp() {
        var pricingEnricher = new PricingEnricher(pricingClient);
        var availabilityEnricher = new AvailabilityEnricher(availabilityClient);
        var customerEnricher = new CustomerEnricher(customerClient);
        service = new ProductAggregatorService(
                catalogClient, productMapper, List.of(pricingEnricher, availabilityEnricher, customerEnricher));
    }



    @Test
    @DisplayName("Happy path: all services respond → full aggregated response")
    void allServicesOk_returnsFullResponse() {
        when(catalogClient.getProduct("P001", "nl-NL")).thenReturn(CATALOG);
        when(pricingClient.getPrice("P001", "nl-NL", "CUST001")).thenReturn(PRICING);
        when(availabilityClient.getAvailability("P001", "nl-NL")).thenReturn(AVAILABILITY);
        when(customerClient.getCustomer("CUST001")).thenReturn(CUSTOMER);

        var response = service.aggregate("P001", "nl-NL", "CUST001");

        assertThat(response.productId()).isEqualTo("P001");
        assertThat(response.name()).isEqualTo("Hydraulic Pump Assembly");
        assertThat(response.pricingStatus()).isEqualTo("OK");
        assertThat(response.pricing()).isNotNull();
        assertThat(response.availabilityStatus()).isEqualTo("OK");
        assertThat(response.availability()).isNotNull();
        assertThat(response.customerStatus()).isEqualTo("OK");
        assertThat(response.customer()).isNotNull();
        assertThat(response.customer().segment()).isEqualTo("DEALER");
    }

    @Test
    @DisplayName("No customer ID → customerStatus=ANONYMOUS, no customer block")
    void noCustomerId_anonymousResponse() {
        when(catalogClient.getProduct("P001", "nl-NL")).thenReturn(CATALOG);
        when(pricingClient.getPrice("P001", "nl-NL", null)).thenReturn(PRICING);
        when(availabilityClient.getAvailability("P001", "nl-NL")).thenReturn(AVAILABILITY);

        var response = service.aggregate("P001", "nl-NL", null);

        assertThat(response.customerStatus()).isEqualTo("ANONYMOUS");
        assertThat(response.customer()).isNull();
    }

    @Test
    @DisplayName("Pricing service fails → pricingStatus=UNAVAILABLE, rest of response intact")
    void pricingFails_partialResponse() {
        when(catalogClient.getProduct(any(), any())).thenReturn(CATALOG);
        when(pricingClient.getPrice(any(), any(), any()))
                .thenThrow(new RuntimeException("PricingService timeout"));
        when(availabilityClient.getAvailability(any(), any())).thenReturn(AVAILABILITY);
        when(customerClient.getCustomer("CUST001")).thenReturn(CUSTOMER);

        var response = service.aggregate("P001", "nl-NL", "CUST001");

        assertThat(response.pricingStatus()).isEqualTo("UNAVAILABLE");
        assertThat(response.pricing()).isNull();
        assertThat(response.availabilityStatus()).isEqualTo("OK");
        assertThat(response.customerStatus()).isEqualTo("OK");
        assertThat(response.name()).isEqualTo("Hydraulic Pump Assembly");
    }

    @Test
    @DisplayName("Availability service fails → availabilityStatus=UNAVAILABLE, rest intact")
    void availabilityFails_partialResponse() {
        when(catalogClient.getProduct(any(), any())).thenReturn(CATALOG);
        when(pricingClient.getPrice(any(), any(), any())).thenReturn(PRICING);
        when(availabilityClient.getAvailability(any(), any()))
                .thenThrow(new RuntimeException("AvailabilityService down"));
        when(customerClient.getCustomer("CUST001")).thenReturn(CUSTOMER);

        var response = service.aggregate("P001", "nl-NL", "CUST001");

        assertThat(response.availabilityStatus()).isEqualTo("UNAVAILABLE");
        assertThat(response.availability()).isNull();
        assertThat(response.pricingStatus()).isEqualTo("OK");
    }

    @Test
    @DisplayName("Both pricing and availability fail → two UNAVAILABLE statuses, product still shown")
    void pricingAndAvailabilityBothFail_productStillShown() {
        when(catalogClient.getProduct(any(), any())).thenReturn(CATALOG);
        when(pricingClient.getPrice(any(), any(), any()))
                .thenThrow(new RuntimeException("PricingService timeout"));
        when(availabilityClient.getAvailability(any(), any()))
                .thenThrow(new RuntimeException("AvailabilityService timeout"));
        when(customerClient.getCustomer("CUST001")).thenReturn(CUSTOMER);

        var response = service.aggregate("P001", "nl-NL", "CUST001");

        assertThat(response.productId()).isEqualTo("P001");
        assertThat(response.pricingStatus()).isEqualTo("UNAVAILABLE");
        assertThat(response.availabilityStatus()).isEqualTo("UNAVAILABLE");
        assertThat(response.customerStatus()).isEqualTo("OK");
    }

    @Test
    @DisplayName("Catalog service fails → exception propagates to caller")
    void catalogFails_requestFails() {
        when(catalogClient.getProduct(any(), any()))
                .thenThrow(new RuntimeException("CatalogService unavailable"));

        assertThatThrownBy(() -> service.aggregate("P001", "nl-NL", null))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("Product not found in catalog → ProductNotFoundException propagated")
    void productNotFound_exceptionPropagated() {
        when(catalogClient.getProduct(eq("X999"), any()))
                .thenThrow(new ProductNotFoundException("Product not found: X999"));

        assertThatThrownBy(() -> service.aggregate("X999", "nl-NL", null))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("X999");
    }

    @Test
    @DisplayName("Flash sale active → flashSaleActive=true and label present in response")
    void flashSaleActive_reflectedInResponse() {
        var flashPricing = new PricingData(
                new BigDecimal("149.99"), new BigDecimal("127.49"),
                new BigDecimal("15.00"), "EUR", true, "Flash Sale – 15% off!"
        );

        when(catalogClient.getProduct(any(), any())).thenReturn(CATALOG);
        when(pricingClient.getPrice(any(), any(), any())).thenReturn(flashPricing);
        when(availabilityClient.getAvailability(any(), any())).thenReturn(AVAILABILITY);

        var response = service.aggregate("P001", "nl-NL", null);

        assertThat(response.pricing().flashSaleActive()).isTrue();
        assertThat(response.pricing().flashSaleLabel()).contains("Flash Sale");
        assertThat(response.pricing().discountPercent()).isEqualTo("15%");
    }

    @Test
    @DisplayName("Customer service fails → customerStatus=UNAVAILABLE, not ANONYMOUS")
    void customerServiceFails_statusIsUnavailable() {
        when(catalogClient.getProduct(any(), any())).thenReturn(CATALOG);
        when(pricingClient.getPrice(any(), any(), any())).thenReturn(PRICING);
        when(availabilityClient.getAvailability(any(), any())).thenReturn(AVAILABILITY);
        when(customerClient.getCustomer("CUST001"))
                .thenThrow(new RuntimeException("CustomerService timeout"));

        var response = service.aggregate("P001", "nl-NL", "CUST001");


        assertThat(response.customerStatus()).isEqualTo("UNAVAILABLE");
        assertThat(response.customer()).isNull();
    }
}
