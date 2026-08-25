package com.autolendio.autolendio_analytics.adapter.out.persistence.repository;

import com.autolendio.autolendio_analytics.adapter.out.persistence.entity.UserCrmNoteEntity;
import com.autolendio.autolendio_analytics.adapter.out.persistence.projection.admin.CrmContactProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserCrmNoteRepository extends JpaRepository<UserCrmNoteEntity, Long> {

    List<UserCrmNoteEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    /**
     * MAX(contactedOn) is the customer's last contact date; it stays null while every note is
     * note-only, which is exactly the "written about but never reached" case the admin list
     * needs to show.
     */
    @Query("""
        SELECT n.userId AS userId,
               COUNT(n) AS noteCount,
               MAX(n.contactedOn) AS lastContactedOn,
               MAX(n.createdAt) AS lastNoteAt
        FROM UserCrmNoteEntity n
        GROUP BY n.userId
        """)
    List<CrmContactProjection> summarizeGroupedByUserId();
}
