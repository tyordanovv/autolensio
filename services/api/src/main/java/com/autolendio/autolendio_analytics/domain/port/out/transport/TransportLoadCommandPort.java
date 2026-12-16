package com.autolendio.autolendio_analytics.domain.port.out.transport;

import com.autolendio.autolendio_analytics.domain.model.transport.TransportLoad;

public interface TransportLoadCommandPort {
    TransportLoad save(TransportLoad load);
    void deleteById(Long id);
}
