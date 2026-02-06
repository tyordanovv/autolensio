package com.autolendio.autolendio_analytics.adapter.out.persistence.entity.json;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PriceHistoryJson(BigDecimal price, String date) {}