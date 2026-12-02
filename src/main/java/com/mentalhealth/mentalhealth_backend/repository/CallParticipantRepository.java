package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.CallParticipant;

public interface CallParticipantRepository extends JpaRepository<CallParticipant, Integer> {

    /** People currently in the call (they joined and haven't left), newest join first. */
    @Query("select p from CallParticipant p where p.callSession.callSessionId = :callId and p.leftAt is null"
            + " order by p.joinedAt desc, p.participantId desc")
    List<CallParticipant> findInCall(@Param("callId") Integer callId);

    @Query("select count(distinct p.user.userId) from CallParticipant p where p.callSession.callSessionId = :callId")
    long countPeopleWhoJoined(@Param("callId") Integer callId);
}
