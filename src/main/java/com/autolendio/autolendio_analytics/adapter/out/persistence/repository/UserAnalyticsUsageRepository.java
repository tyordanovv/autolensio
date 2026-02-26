package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserAnalyticsUsageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface UserAnalyticsUsageRepository extends JpaRepository<UserAnalyticsUsageEntity, Long> {

    List<UserAnalyticsUsageEntity> findByUserIdAndUsageMonthOrderByQueriedAtDesc(
            String userId, String usageMonth);

    @Query("""
        SELECT DISTINCT CONCAT(u.make, ':', u.model, ':', u.generation)
        FROM UserAnalyticsUsageEntity u
        WHERE u.userId = :userId AND u.usageMonth = :month
        """)
    Set<String> findUniqueModelKeysByUserIdAndMonth(
            @Param("userId") String userId,
            @Param("month") String month);

    @Query("""
        SELECT COUNT(u)
        FROM UserAnalyticsUsageEntity u
        WHERE u.userId = :userId AND u.usageMonth = :month
        """)
    int countByUserIdAndMonth(
            @Param("userId") String userId,
            @Param("month") String month);

    @Query("""
        SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END
        FROM UserAnalyticsUsageEntity u
        WHERE u.userId = :userId 
        AND u.make = :make 
        AND u.model = :model 
        AND u.generation = :generation
        AND u.usageMonth = :month
        """)
    boolean existsByUserIdAndModelAndMonth(
            @Param("userId") String userId,
            @Param("make") String make,
            @Param("model") String model,
            @Param("generation") String generation,
            @Param("month") String month);
}