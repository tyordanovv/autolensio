package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.AdminEmailHistoryView;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;

import java.util.List;

public interface AdminEmailUseCase {
    SendAdminEmailResult send(SendAdminEmailCommand command);

    /**
     * Sends one copy of a draft to the admin's own address, personalized as if they were a
     * recipient. Not recorded in history and not subject to the marketing-consent filter — it is a
     * preview, not a send. Returns the address it went to.
     */
    String sendTest(String subject, String htmlBody, String adminUserId);

    List<AdminEmailHistoryView> getHistory();
}
