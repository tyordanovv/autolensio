package com.autolendio.autolendio_analytics.domain.model.govdata;

/**
 * Which МВР table a monthly flow row was derived from. Each one is a different cut of the same
 * first-registration events, so rows of different measures must never be summed together.
 */
public enum RegistrationMeasure {
    /** By make and model ("първоначално регистрирани ... по марка, модел и категория"). */
    FIRST_REG,
    /** By make, model and oblast (certificate fields D.1/D.2). */
    REGION,
    /** By make, model and maximum power band in kW (certificate field P.2). */
    POWER,
    /** By make, model and fuel (certificate field P.3), summed over regions. Covers every vehicle type. */
    FUEL,
    /** National, by the car's age at first registration. No make or model. */
    AGE
}
