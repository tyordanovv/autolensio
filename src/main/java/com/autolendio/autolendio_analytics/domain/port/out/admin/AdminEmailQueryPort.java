package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmail;
import com.autolendio.autolendio_analytics.domain.model.admin.AdminEmailRecipient;

import java.util.Collection;
import java.util.List;

public interface AdminEmailQueryPort {
    List<AdminEmail> findAllOrderByCreatedAtDesc();

    List<AdminEmailRecipient> findRecipientsByEmailIds(Collection<String> emailIds);

    List<AdminEmailRecipient> findPendingRecipients(String emailId);
}
