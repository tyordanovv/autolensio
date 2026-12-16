package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.LoadContactView;

public record LoadContactResponse(String dealerName, String contactName, String phone, String email) {
    public static LoadContactResponse from(LoadContactView view) {
        return new LoadContactResponse(view.dealerName(), view.contactName(), view.phone(), view.email());
    }
}
