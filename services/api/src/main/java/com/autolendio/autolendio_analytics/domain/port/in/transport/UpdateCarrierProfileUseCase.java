package com.autolendio.autolendio_analytics.domain.port.in.transport;

import com.autolendio.autolendio_analytics.application.dto.transport.CarrierProfileView;
import com.autolendio.autolendio_analytics.application.dto.transport.UpdateCarrierProfileCommand;

/** A carrier editing the company details dealers see on its trips (the carrier app's profile screen). */
public interface UpdateCarrierProfileUseCase {

    CarrierProfileView updateProfile(UpdateCarrierProfileCommand command);
}
