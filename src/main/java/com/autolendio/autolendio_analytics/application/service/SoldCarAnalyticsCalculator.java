package com.autolendio.autolendio_analytics.application.service;

import com.autolendio.autolendio_analytics.application.dto.model.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SoldCarAnalyticsCalculator {

    private record FuelGearboxKey(String engine, String gearbox) {}

    public List<FuelGearboxStatsView> fuelGearboxStats(List<SoldCarRaw> rows) {
        return rows.stream()
                .filter(r -> r.lastPrice() != null)
                .collect(Collectors.groupingBy(r ->
                        new FuelGearboxKey(nullToUnknown(r.engine()), nullToUnknown(r.gearbox()))))
                .entrySet().stream()
                .map(e -> {
                    var group = e.getValue();
                    return new FuelGearboxStatsView(
                            e.getKey().engine(),
                            e.getKey().gearbox(),
                            (long) group.size(),
                            avgPrice(group),
                            round1(avgDays(group))
                    );
                })
                .sorted(Comparator.comparingLong(FuelGearboxStatsView::listingsCount).reversed())
                .toList();
    }

    public List<PriceVelocityView> velocityByPriceBucket(List<SoldCarRaw> rows) {
        return rows.stream()
                .filter(r -> r.lastPrice() != null)
                .collect(Collectors.groupingBy(r -> priceBucket(r.lastPrice())))
                .entrySet().stream()
                .map(e -> {
                    var group = e.getValue();
                    return new PriceVelocityView(
                            e.getKey(),
                            (long) group.size(),
                            round0(avgDays(group))
                    );
                })
                .sorted(Comparator.comparingDouble(PriceVelocityView::avgDaysToSell))
                .toList();
    }

    public List<MileageVelocityView> velocityByMileage(List<SoldCarRaw> rows) {
        return rows.stream()
                .filter(r -> r.km() != null)
                .collect(Collectors.groupingBy(r -> mileageRange(r.km())))
                .entrySet().stream()
                .map(e -> {
                    var group = e.getValue();
                    return new MileageVelocityView(
                            e.getKey(),
                            (long) group.size(),
                            round0(avgDays(group))
                    );
                })
                .sorted(Comparator.comparingDouble(MileageVelocityView::avgDaysToSell))
                .toList();
    }

    public List<SoldUnitsTrendView> soldUnitsTrend(List<SoldCarRaw> rows) {
        return rows.stream()
                .collect(Collectors.groupingBy(SoldCarRaw::soldDate, Collectors.counting()))
                .entrySet().stream()
                .map(e -> new SoldUnitsTrendView(e.getKey(), e.getValue()))
                .sorted(Comparator.comparing(SoldUnitsTrendView::date))
                .toList();
    }

    private static double avgDays(List<SoldCarRaw> group) {
        return group.stream()
                .filter(r -> r.listingCreatedAt() != null)
                .mapToLong(r -> ChronoUnit.DAYS.between(r.listingCreatedAt(), r.soldDate()))
                .average()
                .orElse(0.0);
    }

    private static BigDecimal avgPrice(List<SoldCarRaw> group) {
        double avg = group.stream()
                .filter(r -> r.lastPrice() != null)
                .mapToDouble(r -> r.lastPrice().doubleValue())
                .average()
                .orElse(0.0);
        return BigDecimal.valueOf(Math.round(avg));
    }

    private static String nullToUnknown(String value) {
        return value != null ? value : "unknown";
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static double round0(double v) {
        return (double) Math.round(v);
    }

    private static String priceBucket(BigDecimal price) {
        double p = price.doubleValue();
        if (p < 2000)  return "0-2k";
        if (p < 3000)  return "2-3k";
        if (p < 4000)  return "3-4k";
        if (p < 5000)  return "4-5k";
        if (p < 6000)  return "5-6k";
        if (p < 7000)  return "6-7k";
        if (p < 8000)  return "7-8k";
        if (p < 9000)  return "8-9k";
        if (p < 10000) return "9-10k";
        if (p < 12000) return "10-12k";
        if (p < 14000) return "12-14k";
        if (p < 16000) return "14-16k";
        if (p < 18000) return "16-18k";
        if (p < 20000) return "18-20k";
        if (p < 25000) return "20-25k";
        if (p < 30000) return "25-30k";
        if (p < 35000) return "30-35k";
        if (p < 40000) return "35-40k";
        if (p < 45000) return "40-45k";
        if (p < 50000) return "45-50k";
        return "50k+";
    }

    private static String mileageRange(int km) {
        if (km < 10000)  return "0-10k";
        if (km < 20000)  return "10-20k";
        if (km < 30000)  return "20-30k";
        if (km < 40000)  return "30-40k";
        if (km < 50000)  return "40-50k";
        if (km < 60000)  return "50-60k";
        if (km < 70000)  return "60-70k";
        if (km < 80000)  return "70-80k";
        if (km < 90000)  return "80-90k";
        if (km < 100000) return "90-100k";
        if (km < 120000) return "100-120k";
        if (km < 140000) return "120-140k";
        if (km < 160000) return "140-160k";
        if (km < 180000) return "160-180k";
        if (km < 200000) return "180-200k";
        if (km < 250000) return "200-250k";
        return "250k+";
    }
}
