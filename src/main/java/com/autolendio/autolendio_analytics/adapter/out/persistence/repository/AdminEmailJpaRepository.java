package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.AdminEmailEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdminEmailJpaRepository extends JpaRepository<AdminEmailEntity, String> {
    List<AdminEmailEntity> findAllByOrderByCreatedAtDesc();
}
