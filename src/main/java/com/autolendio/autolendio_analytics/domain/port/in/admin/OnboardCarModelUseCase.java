package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.CarModelView;
import com.autolendio.autolendio_analytics.application.dto.carmodel.OnboardCarModelCommand;

public interface OnboardCarModelUseCase {
    CarModelView onboard(OnboardCarModelCommand command);
}
