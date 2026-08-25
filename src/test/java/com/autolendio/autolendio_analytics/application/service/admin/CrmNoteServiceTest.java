package com.autolendio.autolendio_analytics.application.service.admin;

import com.autolendio.autolendio_analytics.application.dto.crm.CrmNoteView;
import com.autolendio.autolendio_analytics.application.dto.crm.SaveCrmNoteCommand;
import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import com.autolendio.autolendio_analytics.infrastructure.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrmNoteServiceTest {

    private static final String CUSTOMER = "customer-1";
    private static final String ADMIN = "admin-1";

    @Mock private CrmNoteQueryPort queryPort;
    @Mock private CrmNoteCommandPort commandPort;
    @Mock private UserQueryPort userQueryPort;

    @InjectMocks private CrmNoteService service;

    private static User user(String id, String email, String first, String last) {
        return User.builder()
                .id(new User.UserId(id))
                .email(new User.Email(email))
                .firstName(first)
                .lastName(last)
                .build();
    }

    private static CrmNote stored(Long id, String note, LocalDate contactedOn) {
        return CrmNote.create(CUSTOMER, ADMIN, note, contactedOn).toBuilder().id(id).build();
    }

    @Test
    void addNoteAttributesItToTheActingAdmin() {
        when(userQueryPort.findById(CUSTOMER)).thenReturn(Optional.of(user(CUSTOMER, "d@example.com", "Ivan", "Petrov")));
        when(userQueryPort.findById(ADMIN)).thenReturn(Optional.of(user(ADMIN, "admin@autolensio.com", "Stoyan", "Tanev")));
        when(commandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CrmNoteView view = service.addNote(
                new SaveCrmNoteCommand(CUSTOMER, ADMIN, "  Called, wants a demo  ", LocalDate.of(2026, 8, 20)));

        ArgumentCaptor<CrmNote> saved = ArgumentCaptor.forClass(CrmNote.class);
        verify(commandPort).save(saved.capture());
        assertEquals(CUSTOMER, saved.getValue().getUserId());
        assertEquals(ADMIN, saved.getValue().getAuthorUserId());
        assertEquals("Called, wants a demo", saved.getValue().getNote());
        assertEquals(LocalDate.of(2026, 8, 20), view.contactedOn());
        assertEquals("Stoyan Tanev", view.authorName());
        assertEquals("admin@autolensio.com", view.authorEmail());
    }

    @Test
    void addNoteRejectsAnUnknownCustomer() {
        when(userQueryPort.findById(CUSTOMER)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () ->
                service.addNote(new SaveCrmNoteCommand(CUSTOMER, ADMIN, "Called", null)));

        verifyNoInteractions(commandPort);
    }

    @Test
    void contactDateInTheFutureIsRejected() {
        when(userQueryPort.findById(CUSTOMER)).thenReturn(Optional.of(user(CUSTOMER, "d@example.com", "Ivan", "Petrov")));

        assertThrows(IllegalArgumentException.class, () -> service.addNote(
                new SaveCrmNoteCommand(CUSTOMER, ADMIN, "Called", LocalDate.now().plusDays(1))));

        verifyNoInteractions(commandPort);
    }

    @Test
    void editKeepsTheOriginalAuthorAndCustomer() {
        when(queryPort.findById(7L)).thenReturn(Optional.of(stored(7L, "Called", null)));
        when(userQueryPort.findById(ADMIN)).thenReturn(Optional.of(user(ADMIN, "admin@autolensio.com", "Stoyan", "Tanev")));
        when(commandPort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // A second admin fixes the entry: attribution and the customer must not move with the edit.
        CrmNoteView view = service.updateNote(7L,
                new SaveCrmNoteCommand(null, "admin-2", "Called, left voicemail", LocalDate.of(2026, 8, 21)));

        assertEquals(ADMIN, view.authorUserId());
        assertEquals(CUSTOMER, view.userId());
        assertEquals("Called, left voicemail", view.note());
        assertEquals(LocalDate.of(2026, 8, 21), view.contactedOn());
    }

    @Test
    void editingOrDeletingAMissingNoteIs404() {
        when(queryPort.findById(99L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.deleteNote(99L));
        verify(commandPort, never()).deleteById(any());
    }

    @Test
    void listResolvesEachAuthorOnceRatherThanPerNote() {
        when(queryPort.findByUserId(CUSTOMER)).thenReturn(List.of(
                stored(3L, "Third call", LocalDate.of(2026, 8, 22)),
                stored(2L, "Second call", null),
                stored(1L, "First call", LocalDate.of(2026, 8, 1))));
        when(userQueryPort.findByIds(anyCollection()))
                .thenReturn(List.of(user(ADMIN, "admin@autolensio.com", "Stoyan", "Tanev")));

        List<CrmNoteView> notes = service.listNotes(CUSTOMER);

        assertEquals(3, notes.size());
        assertTrue(notes.stream().allMatch(n -> "Stoyan Tanev".equals(n.authorName())));
        verify(userQueryPort, times(1)).findByIds(anyCollection());
        verify(userQueryPort, never()).findById(ADMIN);
    }

    @Test
    void anAuthorWhoseAccountIsGoneStillYieldsTheNote() {
        when(queryPort.findByUserId(CUSTOMER)).thenReturn(List.of(stored(1L, "Called", null)));
        when(userQueryPort.findByIds(anyCollection())).thenReturn(List.of());

        CrmNoteView view = service.listNotes(CUSTOMER).getFirst();

        assertEquals("Called", view.note());
        assertNull(view.authorName());
        assertNull(view.authorEmail());
    }
}
