package com.autolendio.autolendio_analytics.domain.port.out;

import com.autolendio.autolendio_analytics.domain.model.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.AdminEmailRecipient;

import java.util.Collection;
import java.util.List;

public interface AdminEmailQueryPort {
    List<AdminEmail> findAllOrderByCreatedAtDesc();

    List<AdminEmailRecipient> findRecipientsByEmailIds(Collection<String> emailIds);

    List<AdminEmailRecipient> findPendingRecipients(String emailId);
}
