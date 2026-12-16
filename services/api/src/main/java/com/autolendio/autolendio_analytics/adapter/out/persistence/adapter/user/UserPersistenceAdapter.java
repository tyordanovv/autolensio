package com.autolendio.autolendio_analytics.adapter.out.persistence.adapter.user;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.repository.UserJpaRepository;
import com.autolendio.autolendio_analytics.domain.model.auth.User;
import com.autolendio.autolendio_analytics.domain.port.out.auth.UserQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class UserPersistenceAdapter
        implements UserQueryPort {

    private final UserJpaRepository repository;
    private final UserEntityMapper mapper;

    @Override
    public Optional<User> findById(String id) {
        return repository.findById(id)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return repository.findByEmail(email)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<User> findByUnsubscribeToken(String unsubscribeToken) {
        return repository.findByUnsubscribeToken(unsubscribeToken)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<User> findByGoogleSubject(String googleSubject) {
        return repository.findByGoogleSubject(googleSubject)
                .map(mapper::toDomain);
    }

    @Override
    public Optional<User> findByEmailIgnoreCase(String email) {
        return repository.findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(email)
                .map(mapper::toDomain);
    }

    @Override
    public User save(User user) {
        UserEntity entity = mapper.toEntity(user);
        UserEntity saved = repository.save(entity);
        return mapper.toDomain(saved);
    }

    @Override
    public boolean existsByEmail(String email) {
        return repository.existsByEmail(email);
    }

    @Override
    public List<User> findAll() {
        return repository.findAll().stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<User> findByIds(Collection<String> ids) {
        return repository.findAllById(ids).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<User> findCreatedBetween(Instant from, Instant to) {
        return repository.findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(from, to).stream()
                .map(mapper::toDomain)
                .toList();
    }
}