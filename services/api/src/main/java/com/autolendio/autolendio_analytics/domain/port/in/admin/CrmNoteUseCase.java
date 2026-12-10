package com.autolendio.autolendio_analytics.domain.port.in.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.autolendio.autolendio_analytics.application.dto.crm.CrmNoteView;
import com.autolendio.autolendio_analytics.application.dto.crm.SaveCrmNoteCommand;

import java.util.List;

/** Admin-only CRM notes on customers. Nothing here is ever exposed to the customer themselves. */
public interface CrmNoteUseCase {

    /** Newest first. */
    List<CrmNoteView> listNotes(String userId);

    /** CRM state for every customer that has notes, for joining into the admin user list. */
    List<CrmContactSummary> summarizeContacts();

    CrmNoteView addNote(SaveCrmNoteCommand command);

    CrmNoteView updateNote(Long noteId, SaveCrmNoteCommand command);

    void deleteNote(Long noteId);
}
