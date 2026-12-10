package com.autolendio.autolendio_analytics.domain.port.out.system;

import com.autolendio.autolendio_analytics.domain.model.system.EmailMessage;

public interface EmailNotificationPort {
    void send(EmailMessage message);

    void sendSync(EmailMessage message);
}
