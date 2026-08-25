package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.crmnote;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserCrmNoteEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserCrmNoteRepository;
import com.autolendio.autolendio_analytics.domain.model.admin.CrmNote;
import com.autolendio.autolendio_analytics.domain.port.out.admin.CrmNoteCommandPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class CrmNoteCommandAdapter implements CrmNoteCommandPort {

    private final UserCrmNoteRepository repository;

    @Override
    public CrmNote save(CrmNote note) {
        log.debug("Saving CRM note for customer: {}", note.getUserId());
        UserCrmNoteEntity saved = repository.save(CrmNoteEntityMapper.toEntity(note));
        return CrmNoteEntityMapper.toDomain(saved);
    }

    @Override
    public void deleteById(Long id) {
        log.debug("Deleting CRM note with id: {}", id);
        repository.deleteById(id);
    }
}
