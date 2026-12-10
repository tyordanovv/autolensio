package com.autolendio.autolendio_analytics.application.dto.govdata;

/** Registrations of one cell over the flow's month (or months, when a snapshot was missing upstream). */
public record RegistrationFlow(RegistrationCell cell, int registrations) {
}
