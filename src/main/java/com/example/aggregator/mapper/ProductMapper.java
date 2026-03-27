package com.example.aggregator.mapper;

import com.example.aggregator.model.*;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.Locale;

@Mapper(componentModel = "spring")
public interface ProductMapper {

    @Mapping(target = "productId", source = "catalog.productId")
    @Mapping(target = "name", source = "catalog.name")
    @Mapping(target = "description", source = "catalog.description")
    @Mapping(target = "category", source = "catalog.category")
    @Mapping(target = "imageUrls", source = "catalog.imageUrls")
    @Mapping(target = "specifications", source = "catalog.specifications")
    @Mapping(target = "brand", source = "catalog.brand")
    @Mapping(target = "partNumber", source = "catalog.partNumber")
    @Mapping(target = "marketCode", source = "marketCode")
    @Mapping(target = "language", source = "marketCode", qualifiedByName = "extractLanguage")
    @Mapping(target = "pricing", expression = "java(mapPricing(pricing, marketCode))")
    @Mapping(target = "availability", source = "availability")
    @Mapping(target = "customer", source = "customer")
    AggregatedProductResponse toResponse(
            CatalogData catalog,
            String marketCode,
            PricingData pricing,
            AvailabilityData availability,
            CustomerData customer,
            String pricingStatus,
            String availabilityStatus,
            String customerStatus);

    @Named("extractLanguage")
    default String extractLanguage(String marketCode) {
        return marketCode != null ? marketCode.split("-")[1].toUpperCase() : "EN";
    }

    default PricingInfo mapPricing(PricingData p, String marketCode) {
        if (p == null) return null;
        return new PricingInfo(
                formatPrice(p.basePrice(), p.currency()),
                formatPrice(p.finalPrice(), p.currency()),
                p.discountPercent().compareTo(BigDecimal.ZERO) > 0
                        ? p.discountPercent().stripTrailingZeros().toPlainString() + "%"
                        : null,
                p.currency(),
                p.flashSaleActive(),
                p.flashSaleLabel()
        );
    }

    @Mapping(target = "stockStatus", expression = "java(availability.stockStatus().name())")
    AvailabilityInfo mapAvailability(AvailabilityData availability);

    @Mapping(target = "customerId", source = "customerId")
    @Mapping(target = "segment", source = "segment")
    @Mapping(target = "isPremium", source = "isPremium")
    CustomerInfo mapCustomer(CustomerData customer);

    default String formatPrice(BigDecimal amount, String currencyCode) {
        try {
            Currency currency = Currency.getInstance(currencyCode);
            NumberFormat fmt = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("nl"));
            fmt.setCurrency(currency);
            return fmt.format(amount);
        } catch (Exception e) {
            return amount.toPlainString() + " " + currencyCode;
        }
    }
}
