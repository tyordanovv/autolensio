package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.adminemail.AdminEmailHistoryView;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailCommand;
import com.autolendio.autolendio_analytics.application.dto.adminemail.SendAdminEmailResult;

import java.util.List;

public interface AdminEmailUseCase {
    SendAdminEmailResult send(SendAdminEmailCommand command);

    List<AdminEmailHistoryView> getHistory();
}
