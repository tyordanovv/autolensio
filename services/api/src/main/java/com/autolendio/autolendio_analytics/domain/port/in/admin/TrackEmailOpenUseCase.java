package com.autolendio.autolendio_analytics.domain.port.in.admin;

/**
 * Engagement beacons for every tracked email — admin campaigns and lifecycle emails share one
 * token space, so the pixel and the click endpoint do not need to know which kind they hit.
 * Unknown tokens are ignored silently: these endpoints are anonymous and must not reveal which
 * tokens exist.
 */
public interface TrackEmailOpenUseCase {
    void trackOpen(String trackingToken);

    void trackClick(String trackingToken);
}
