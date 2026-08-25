package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.crmnote;

import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserCrmNoteRepository;
import com.autolendio.autolendio_analytics.application.dto.crm.CrmContactSummary;
import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CrmNoteQueryAdapter implements CrmNoteQueryPort {

    private final UserCrmNoteRepository repository;

    @Override
    public List<CrmNote> findByUserId(String userId) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(CrmNoteEntityMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<CrmNote> findById(Long id) {
        return repository.findById(id).map(CrmNoteEntityMapper::toDomain);
    }

    @Override
    public List<CrmContactSummary> summarizeAll() {
        return repository.summarizeGroupedByUserId().stream()
                .map(p -> new CrmContactSummary(
                        p.getUserId(),
                        p.getNoteCount() == null ? 0L : p.getNoteCount(),
                        p.getLastContactedOn(),
                        p.getLastNoteAt()))
                .toList();
    }
}
