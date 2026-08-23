package com.autolendio.autolendio_analytics.application.comparables;

/**
 * Which rung of the {@link ComparableSliceResolver} ladder produced the accepted slice.
 * Every surface that shows comparable-derived numbers must also show how wide the net was
 * cast to get them — a median over the whole generation is a different claim from a median
 * over the car's exact spec.
 */
public enum ComparableScope {
    /** Full spec matched, including the PS band around the car's own power. */
    SPEC,
    /** PS was known but its band was too thin — the slice covers all power variants. */
    PS_RELAXED,
    /** Year window widened (±2, clamped to the generation's production years). */
    YEAR_WIDENED,
    /** Whole generation — every spec slice was too thin. */
    GENERATION
}
