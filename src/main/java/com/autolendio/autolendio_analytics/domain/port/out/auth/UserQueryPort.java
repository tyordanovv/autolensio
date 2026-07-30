package com.autolendio.autolendio_analytics.domain.port.out.auth;

import com.autolendio.autolendio_analytics.domain.model.auth.User;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserQueryPort {
    Optional<User> findById(String id);
    Optional<User> findByEmail(String email);
    Optional<User> findByUnsubscribeToken(String unsubscribeToken);
    boolean existsByEmail(String email);
    User save(User user);
    List<User> findAll();
    List<User> findByIds(Collection<String> ids);
}
