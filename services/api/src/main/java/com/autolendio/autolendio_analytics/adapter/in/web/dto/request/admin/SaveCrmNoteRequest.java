package com.autolendio.autolendio_analytics.adapter.in.web.dto.request.admin;

import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/**
 * @param contactedOn optional ISO date (yyyy-MM-dd) the customer was actually contacted on;
 *                    omit or send null for an entry that is only a note.
 */
public record SaveCrmNoteRequest(
        @NotBlank(message = "Note cannot be blank")
        @Size(max = CrmNote.MAX_NOTE_LENGTH, message = "Note cannot exceed {max} characters")
        String note,

        @PastOrPresent(message = "Contact date cannot be in the future")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate contactedOn
) {}
