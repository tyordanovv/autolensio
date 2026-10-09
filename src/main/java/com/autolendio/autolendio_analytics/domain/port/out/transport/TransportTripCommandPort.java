package com.autolendio.autolendio_analytics.domain.port.out.transport;

import com.autolendio.autolendio_analytics.domain.model.transport.TransportTrip;

public interface TransportTripCommandPort {
    TransportTrip save(TransportTrip trip);
    void deleteById(Long id);
}
