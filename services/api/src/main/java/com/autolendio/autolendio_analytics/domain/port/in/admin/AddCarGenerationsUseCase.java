package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.carmodel.AddCarGenerationsCommand;
import com.autolendio.autolendio_analytics.domain.model.car.CarGeneration;

import java.util.List;

public interface AddCarGenerationsUseCase {
    List<CarGeneration> addGenerations(AddCarGenerationsCommand command);
}
