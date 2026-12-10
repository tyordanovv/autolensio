package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;

import java.time.Instant;
import java.util.List;

public interface AdminEmailCommandPort {
    void saveEmailWithRecipients(AdminEmail email, List<AdminEmailRecipient> recipients);

    void markRecipientSent(String recipientId, Instant sentAt);

    void markRecipientFailed(String recipientId, Instant attemptedAt, String errorMessage);

    void markOpenedIfFirst(String trackingToken, Instant openedAt);

    /** First click on a tracked link; also counts as an open, since a click proves one. */
    void markClickedIfFirst(String trackingToken, Instant clickedAt);
}
