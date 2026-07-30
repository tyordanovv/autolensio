package com.autolendio.autolendio_analytics.application.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * PERCENTILE_CONT-style linear interpolation, shared by every surface that must agree
 * with the SQL-side dashboard aggregates on the same numbers (analytics calculator,
 * consumer price-band resolver, ...). Input must already be sorted ascending.
 */
public final class PercentileMath {

    private PercentileMath() {
    }

    public static BigDecimal percentilePrice(List<BigDecimal> sortedValues, double percentile) {
        Double value = interpolate(sortedValues.stream().map(BigDecimal::doubleValue).toList(), percentile);
        return value != null ? BigDecimal.valueOf(value).setScale(0, RoundingMode.HALF_UP) : null;
    }

    public static Double interpolate(List<Double> sortedValues, double percentile) {
        if (sortedValues.isEmpty()) {
            return null;
        }
        double position = percentile * (sortedValues.size() - 1);
        int lower = (int) Math.floor(position);
        int upper = (int) Math.ceil(position);
        double fraction = position - lower;
        return sortedValues.get(lower) + fraction * (sortedValues.get(upper) - sortedValues.get(lower));
    }
}
