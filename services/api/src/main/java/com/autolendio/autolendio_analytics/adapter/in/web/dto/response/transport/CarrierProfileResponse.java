package com.autolendio.autolendio_analytics.adapter.in.web.dto.response.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.CarrierProfileView;

public record CarrierProfileResponse(
        String companyName,
        String companyCity,
        String companyEik,
        String phone,
        boolean carrierVerified,
        /** True when this edit removed the verified label (new company name or ЕИК). */
        boolean verificationReset
) {
    public static CarrierProfileResponse from(CarrierProfileView view) {
        return new CarrierProfileResponse(view.companyName(), view.companyCity(), view.companyEik(),
                view.phone(), view.carrierVerified(), view.verificationReset());
    }
}
