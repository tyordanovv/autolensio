package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import jakarta.validation.constraints.NotNull;

public record UpdateCarrierVerifiedRequest(@NotNull Boolean verified) {}
