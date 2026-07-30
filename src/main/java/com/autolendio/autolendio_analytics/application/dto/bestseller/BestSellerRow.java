package com.autolendio.autolendio_analytics.application.dto.bestseller;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record BestSellerRow(
        String make,
        String model,
        String generation,
        long soldCount,
        BigDecimal priceMedian
) {
}
