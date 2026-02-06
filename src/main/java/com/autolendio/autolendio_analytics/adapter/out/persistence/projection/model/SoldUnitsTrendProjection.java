package com.autolendio.autolendio_analytics.adapter.out.persistence.projection.model;

import java.time.LocalDate;

public interface SoldUnitsTrendProjection {
    LocalDate getDate();
    Long getSoldUnits();
}