package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.ConsumerLead;

import java.util.Optional;

public interface ConsumerLeadQueryPort {

    Optional<ConsumerLead> find(String email, ConsumerLead.Intent intent);
}
