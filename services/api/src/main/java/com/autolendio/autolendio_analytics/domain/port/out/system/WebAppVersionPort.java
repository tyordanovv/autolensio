package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.domain.model.system.DeployedVersion;

import java.util.Optional;

/** The version a deployed web app reports at {@code <baseUrl>/version.json} (written by its deploy workflow). */
public interface WebAppVersionPort {

    /** Empty when the app cannot be reached or has no {@code version.json} yet; never throws. */
    Optional<DeployedVersion> fetch(String baseUrl);
}
