package com.autolendio.autolendio_analytics.domain.port.out.govdata;

import com.autolendio.autolendio_analytics.application.dto.govdata.DimensionCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.ModelCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.MonthlyCount;
import com.autolendio.autolendio_analytics.application.dto.govdata.SnapshotRecord;
import com.autolendio.autolendio_analytics.domain.model.govdata.RegistrationMeasure;
import com.autolendio.autolendio_analytics.domain.model.govdata.VehicleCondition;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Reads over the monthly flows. Every per-model read sums the raw МВР strings whose alias counts toward
 * the model: CONFIRMED, or SUGGESTED with confidence at least {@code minConfidence}. Make and model match
 * the catalog case-insensitively. Month bounds are inclusive and always first-of-month dates.
 */
public interface GovRegistrationQueryPort {

    Optional<LocalDate> findLatestMonth();

    List<MonthlyCount> modelMonthly(String make, String model, LocalDate fromMonth, double minConfidence);

    List<DimensionCount> modelByDimension(String make, String model, RegistrationMeasure measure,
                                          LocalDate fromMonth, LocalDate toMonth, double minConfidence);

    /** How many raw strings currently count toward the model. */
    int countAliases(String make, String model, double minConfidence);

    /** Every raw row of FIRST_REG, mapped or not: the national total. */
    List<MonthlyCount> nationalMonthly(LocalDate fromMonth);

    /** National rows of a measure without a make/model (AGE). */
    List<DimensionCount> nationalByDimension(RegistrationMeasure measure, LocalDate fromMonth, LocalDate toMonth);

    /** FIRST_REG summed per mapped catalog model over the window, largest first. */
    List<ModelCount> modelTotals(LocalDate fromMonth, LocalDate toMonth, VehicleCondition condition, double minConfidence);

    /** Catalog models at least one counting alias points to, as lower-case "make|model". */
    Set<String> findMappedModelKeys(double minConfidence);

    /**
     * National used FIRST_REG per month, only for months whose flow covers exactly that month: a bridged
     * two-month diff is not a month and would distort any seasonal ratio.
     */
    Map<LocalDate, Long> nationalUsedSingleMonths();

    /**
     * Used registrations by fuel over the window, restricted to raw make/model strings that also appear in
     * FIRST_REG: the FUEL table has no vehicle type, and this is what keeps it to passenger cars.
     */
    List<DimensionCount> nationalUsedByFuel(LocalDate fromMonth, LocalDate toMonth);

    /** Calendar years in which the measure has all twelve single months. */
    List<Integer> completeYears(RegistrationMeasure measure);

    Set<String> findIngestedDatasetUris(String source);

    List<SnapshotRecord> findRecentSnapshots(int limit);
}
