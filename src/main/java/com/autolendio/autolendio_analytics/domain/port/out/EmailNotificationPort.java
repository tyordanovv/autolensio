package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.EmailMessage;

public interface EmailNotificationPort {
    void send(EmailMessage message);

    void sendSync(EmailMessage message);
}
