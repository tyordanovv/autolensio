package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripContactView;

public record TripContactResponse(String companyName, String phone, String email) {
    public static TripContactResponse from(TripContactView view) {
        return new TripContactResponse(view.companyName(), view.phone(), view.email());
    }
}
