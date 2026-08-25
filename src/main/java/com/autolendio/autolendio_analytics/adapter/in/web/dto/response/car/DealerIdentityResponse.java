package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.car;

import com.autolendio.autolendio_analytics.application.dto.dealer.DealerIdentity;

public record DealerIdentityResponse(
        String userId,
        String dealershipName,
        String firstName,
        String lastName,
        String phone,
        boolean active
) {
    public static DealerIdentityResponse from(DealerIdentity dealer) {
        return new DealerIdentityResponse(
                dealer.userId(),
                dealer.dealershipName(),
                dealer.firstName(),
                dealer.lastName(),
                dealer.phone(),
                dealer.active()
        );
    }
}
