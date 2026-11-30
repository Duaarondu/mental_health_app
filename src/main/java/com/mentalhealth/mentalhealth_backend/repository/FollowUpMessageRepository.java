package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.FollowUpMessage;

public interface FollowUpMessageRepository extends JpaRepository<FollowUpMessage, Integer> {

    /** One conversation, oldest first. */
    @Query("select m from FollowUpMessage m where m.client.userId = :clientId and m.therapist.userId = :therapistId"
            + " order by m.sentAt, m.messageId")
    List<FollowUpMessage> findThread(@Param("clientId") Integer clientId, @Param("therapistId") Integer therapistId);

    /** Every message in any of this user's conversations, newest first. */
    @Query("select m from FollowUpMessage m where m.client.userId = :userId or m.therapist.userId = :userId"
            + " order by m.sentAt desc, m.messageId desc")
    List<FollowUpMessage> findAllFor(@Param("userId") Integer userId);
}
