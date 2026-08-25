package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.autolendio.autolendio_analytics.application.dto.crm.CrmNoteView;
import com.autolendio.autolendio_analytics.application.dto.crm.SaveCrmNoteCommand;
import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.in.admin.CrmNoteUseCase;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The admin CRM: what we told a customer, and when we last actually reached them.
 * <p>
 * Every note is attributed to the admin who wrote it, but their name and email are resolved
 * live from {@code users} at read time rather than copied onto the row — the log should not
 * still be quoting an email address someone changed a year ago.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CrmNoteService implements CrmNoteUseCase {

    private final CrmNoteQueryPort queryPort;
    private final CrmNoteCommandPort commandPort;
    private final UserQueryPort userQueryPort;

    @Override
    public List<CrmNoteView> listNotes(String userId) {
        log.debug("Listing CRM notes for customer '{}' (admin)", userId);

        List<CrmNote> notes = queryPort.findByUserId(userId);
        return toViews(notes);
    }

    @Override
    public List<CrmContactSummary> summarizeContacts() {
        log.debug("Summarizing CRM contact state for all customers (admin)");

        return queryPort.summarizeAll();
    }

    @Transactional
    @Override
    public CrmNoteView addNote(SaveCrmNoteCommand command) {
        // A note about a customer who does not exist is a typo'd id, not a note worth keeping.
        requireUser(command.userId());

        CrmNote saved = commandPort.save(CrmNote.create(
                command.userId(), command.authorUserId(), command.note(), command.contactedOn()));

        log.info("Admin '{}' added CRM note {} for customer '{}' (contactedOn={})",
                command.authorUserId(), saved.getId(), command.userId(), command.contactedOn());

        return toView(saved);
    }

    @Transactional
    @Override
    public CrmNoteView updateNote(Long noteId, SaveCrmNoteCommand command) {
        CrmNote existing = requireNote(noteId);

        CrmNote saved = commandPort.save(existing.edit(command.note(), command.contactedOn()));

        log.info("Admin '{}' edited CRM note {} (contactedOn={})",
                command.authorUserId(), noteId, command.contactedOn());

        return toView(saved);
    }

    @Transactional
    @Override
    public void deleteNote(Long noteId) {
        requireNote(noteId);
        commandPort.deleteById(noteId);

        log.info("Deleted CRM note {}", noteId);
    }

    private CrmNote requireNote(Long noteId) {
        return queryPort.findById(noteId)
                .orElseThrow(() -> new NotFoundException("CRM note not found: " + noteId));
    }

    private void requireUser(String userId) {
        if (userQueryPort.findById(userId).isEmpty()) {
            throw new NotFoundException("User not found: " + userId);
        }
    }

    private List<CrmNoteView> toViews(List<CrmNote> notes) {
        // One batched lookup for every distinct author in the list, not one per note.
        Map<String, User> authors = userQueryPort.findByIds(
                        notes.stream().map(CrmNote::getAuthorUserId).distinct().toList())
                .stream()
                .collect(Collectors.toMap(u -> u.getId().value(), Function.identity()));

        return notes.stream().map(note -> toView(note, authors.get(note.getAuthorUserId()))).toList();
    }

    private CrmNoteView toView(CrmNote note) {
        return toView(note, userQueryPort.findById(note.getAuthorUserId()).orElse(null));
    }

    private CrmNoteView toView(CrmNote note, User author) {
        return new CrmNoteView(
                note.getId(),
                note.getUserId(),
                note.getAuthorUserId(),
                authorName(author),
                Optional.ofNullable(author).map(u -> u.getEmail().value()).orElse(null),
                note.getNote(),
                note.getContactedOn(),
                note.getCreatedAt(),
                note.getUpdatedAt()
        );
    }

    /** Null rather than a placeholder: the UI decides how to render an author it cannot name. */
    private static String authorName(User author) {
        if (author == null) {
            return null;
        }
        String name = ((author.getFirstName() == null ? "" : author.getFirstName()) + " "
                + (author.getLastName() == null ? "" : author.getLastName())).trim();
        return name.isEmpty() ? null : name;
    }
}
