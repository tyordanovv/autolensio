package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.TripView;

public record TripStopResponse(int position, String countryCode, String city) {
    public static TripStopResponse from(TripView.TripStopView view) {
        return new TripStopResponse(view.position(), view.countryCode(), view.city());
    }
}
