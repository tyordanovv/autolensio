package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.ConsumerLeadEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsumerLeadJpaRepository extends JpaRepository<ConsumerLeadEntity, ConsumerLeadEntity.Pk> {
}
