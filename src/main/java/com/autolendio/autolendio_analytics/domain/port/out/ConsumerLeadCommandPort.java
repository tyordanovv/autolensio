package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.ConsumerLead;

public interface ConsumerLeadCommandPort {

    /** Inserts the lead or, when a row for (email, intent) exists, overwrites it. */
    void save(ConsumerLead lead);
}
