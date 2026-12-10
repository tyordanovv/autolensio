package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.transport;

import jakarta.validation.constraints.Min;

public record UpdateFreeSpotsRequest(@Min(0) int freeSpots) {}
