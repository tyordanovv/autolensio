package com.autolendio.autolendio_analytics.domain.port.out.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;

public interface CrmNoteCommandPort {
    CrmNote save(CrmNote note);
    void deleteById(Long id);
}
