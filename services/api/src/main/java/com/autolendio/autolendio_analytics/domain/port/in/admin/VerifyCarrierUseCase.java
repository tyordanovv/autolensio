package com.autolendio.autolendio_analytics.domain.port.in.admin;

/** Admin-only: marks a carrier company as checked (ЕИК + phone call) or reverts that. */
public interface VerifyCarrierUseCase {
    void setVerified(String userId, boolean verified);
}
