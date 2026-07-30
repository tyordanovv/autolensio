package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserEntity, String> {
    Optional<UserEntity> findByEmail(String email);
    Optional<UserEntity> findByUnsubscribeToken(String unsubscribeToken);
    boolean existsByEmail(String email);

    /**
     * Targeted single-column write instead of load-map-save, so the dealer import flow
     * doesn't have to drag the whole User domain model through a mapper for one field.
     */
    @Modifying
    @Query(value = "UPDATE users SET storefront_url = :url, updated_at = NOW() WHERE id = :id",
            nativeQuery = true)
    int updateStorefrontUrl(@Param("id") String userId, @Param("url") String storefrontUrl);
}
