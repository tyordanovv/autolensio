package com.autolendio.autolendio_analytics.domain.port.out.consumer;

import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;

import java.util.Optional;

public interface ConsumerLeadQueryPort {

    Optional<ConsumerLead> find(String email, ConsumerLead.Intent intent);
}
