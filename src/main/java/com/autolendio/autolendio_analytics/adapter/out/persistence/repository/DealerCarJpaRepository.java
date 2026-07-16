package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.DealerCarEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DealerCarJpaRepository extends JpaRepository<DealerCarEntity, Long> {
    List<DealerCarEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    List<DealerCarEntity> findAllByOrderByCreatedAtDesc();
}
