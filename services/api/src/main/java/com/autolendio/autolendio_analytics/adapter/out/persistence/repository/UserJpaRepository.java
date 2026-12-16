package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserEntity, String> {
    Optional<UserEntity> findByEmail(String email);
    Optional<UserEntity> findByUnsubscribeToken(String unsubscribeToken);
    boolean existsByEmail(String email);
    Optional<UserEntity> findByGoogleSubject(String googleSubject);
    Optional<UserEntity> findFirstByEmailIgnoreCaseOrderByCreatedAtAsc(String email);
    List<UserEntity> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtAsc(Instant from, Instant to);

    /**
     * Targeted single-column write instead of load-map-save, so the dealer import flow
     * doesn't have to drag the whole User domain model through a mapper for one field.
     */
    @Modifying
    @Query(value = "UPDATE users SET storefront_url = :url, updated_at = NOW() WHERE id = :id",
            nativeQuery = true)
    int updateStorefrontUrl(@Param("id") String userId, @Param("url") String storefrontUrl);

    // updated_at deliberately untouched: it records profile changes, not visits.
    @Modifying
    @Query(value = "UPDATE users SET last_seen_at = :now WHERE id = :id AND (last_seen_at IS NULL OR last_seen_at < :staleBefore)",
            nativeQuery = true)
    int touchLastSeen(@Param("id") String userId, @Param("now") java.time.Instant now,
                      @Param("staleBefore") java.time.Instant staleBefore);
}
