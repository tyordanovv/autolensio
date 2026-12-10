package com.autolendio.autolendio_analytics.adapter.in.web.controller;

import com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin.SaveCrmNoteRequest;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.CrmContactSummaryResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.dto.response.admin.CrmNoteResponse;
import com.autolendio.autolendio_analytics.adapter.in.web.security.CustomUserDetails;
import com.autolendio.autolendio_analytics.application.dto.crm.SaveCrmNoteCommand;
import com.autolendio.autolendio_analytics.domain.port.in.admin.CrmNoteUseCase;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * The admin CRM over the customer base: notes on a customer plus the date they were last
 * actually contacted. Admin-only in full — none of this is visible to the customer, so no
 * endpoint here has a dealer-facing counterpart.
 */
@RestController
@RequestMapping("/api/admin/crm")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class CrmNoteController {

    private final CrmNoteUseCase crmNoteUseCase;

    /**
     * CRM state for every customer that has notes, in one call — the admin user list joins it
     * client-side instead of asking per row.
     */
    @GetMapping("/contacts")
    public ResponseEntity<List<CrmContactSummaryResponse>> summarizeContacts() {
        log.info("Admin fetching CRM contact summary");

        return ResponseEntity.ok(crmNoteUseCase.summarizeContacts().stream()
                .map(CrmContactSummaryResponse::from)
                .toList());
    }

    @GetMapping("/users/{userId}/notes")
    public ResponseEntity<List<CrmNoteResponse>> listNotes(@PathVariable String userId) {
        log.info("Admin fetching CRM notes for customer '{}'", userId);

        return ResponseEntity.ok(crmNoteUseCase.listNotes(userId).stream()
                .map(CrmNoteResponse::from)
                .toList());
    }

    @PostMapping("/users/{userId}/notes")
    public ResponseEntity<CrmNoteResponse> addNote(
            @PathVariable String userId,
            @Valid @RequestBody SaveCrmNoteRequest request,
            @AuthenticationPrincipal CustomUserDetails admin
    ) {
        log.info("Admin '{}' adding CRM note for customer '{}'", admin.getUserId(), userId);

        CrmNoteResponse created = CrmNoteResponse.from(crmNoteUseCase.addNote(
                new SaveCrmNoteCommand(userId, admin.getUserId(), request.note(), request.contactedOn())));

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/notes/{noteId}")
    public ResponseEntity<CrmNoteResponse> updateNote(
            @PathVariable Long noteId,
            @Valid @RequestBody SaveCrmNoteRequest request,
            @AuthenticationPrincipal CustomUserDetails admin
    ) {
        log.info("Admin '{}' updating CRM note {}", admin.getUserId(), noteId);

        // userId is null: an edit never moves a note to a different customer, so the service
        // keeps the one already on the row.
        return ResponseEntity.ok(CrmNoteResponse.from(crmNoteUseCase.updateNote(
                noteId, new SaveCrmNoteCommand(null, admin.getUserId(), request.note(), request.contactedOn()))));
    }

    @DeleteMapping("/notes/{noteId}")
    public ResponseEntity<Void> deleteNote(@PathVariable Long noteId) {
        log.info("Admin deleting CRM note {}", noteId);

        crmNoteUseCase.deleteNote(noteId);
        return ResponseEntity.noContent().build();
    }
}
