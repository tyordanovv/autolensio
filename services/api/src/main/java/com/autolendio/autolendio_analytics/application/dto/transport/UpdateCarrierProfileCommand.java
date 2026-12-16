package com.autolendio.autolendio_analytics.application.dto.transport;

/** @param companyEik optional; blank means "none" */
public record UpdateCarrierProfileCommand(
        String carrierId,
        String companyName,
        String companyCity,
        String companyEik,
        String phone
) {
}
