package com.autolendio.autolendio_analytics.domain.model.govdata;

/** Why a model has no supply cover and no signal. First matching reason wins, in declaration order. */
public enum SignalExclusion {
    /** Scraped only from a model year on, while МВР counts every year: the two sides describe different cars. */
    SCOPE_FLOOR,
    /** Coverage started too recently for a 90-day sold window and listing ages to mean anything. */
    NEW_MODEL,
    /** No МВР spelling maps to the model yet. */
    UNMAPPED,
    /** Too few used imports per year for the count to be more than noise. */
    LOW_IMPORTS,
    /** Too few live listings. */
    THIN_LISTINGS
}
