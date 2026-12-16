package com.autolendio.autolendio_analytics.application.dto.transport;

/** What a carrier gets on "Покажи контакта": who to call at the dealership, and how. */
public record LoadContactView(
        String dealerName,
        String contactName,
        String phone,
        String email
) {}
