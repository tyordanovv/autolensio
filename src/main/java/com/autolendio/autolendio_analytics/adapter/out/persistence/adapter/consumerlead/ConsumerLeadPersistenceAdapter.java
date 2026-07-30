package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.consumerlead;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.ConsumerLeadEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.ConsumerLeadJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.consumer.ConsumerLead;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadCommandPort;
import com.autolendio.autolendio_analytics.domain.port.out.consumer.ConsumerLeadQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class ConsumerLeadPersistenceAdapter implements ConsumerLeadCommandPort, ConsumerLeadQueryPort {

    private final ConsumerLeadJpaRepository repository;

    @Override
    @Transactional
    public void save(ConsumerLead lead) {
        repository.save(ConsumerLeadEntityMapper.toEntity(lead));
    }

    @Override
    public Optional<ConsumerLead> find(String email, ConsumerLead.Intent intent) {
        return repository.findById(new ConsumerLeadEntity.Pk(email, intent))
                .map(ConsumerLeadEntityMapper::toDomain);
    }
}
