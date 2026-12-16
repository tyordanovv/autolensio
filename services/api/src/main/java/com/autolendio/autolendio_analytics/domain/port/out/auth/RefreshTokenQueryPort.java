package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.RefreshToken;

import java.util.Optional;

public interface RefreshTokenQueryPort {

    Optional<RefreshToken> findByHash(String tokenHash);
}
