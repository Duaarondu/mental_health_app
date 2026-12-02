package com.mentalhealth.mentalhealth_backend.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.CallSignal;

public interface CallSignalRepository extends JpaRepository<CallSignal, Integer> {

    /** Signals for me in this call that I haven't fetched yet (id > afterId) and that haven't expired. */
    @Query("select s from CallSignal s where s.callSession.callSessionId = :callId and s.recipientUserId = :userId"
            + " and s.signalId > :afterId and s.expiresAt > :now order by s.signalId")
    List<CallSignal> findNewFor(@Param("callId") Integer callId, @Param("userId") Integer userId,
            @Param("afterId") Integer afterId, @Param("now") LocalDateTime now);

    /** Signals waiting for this person in this call (they were for an earlier connection of theirs). */
    @Modifying
    @Query("delete from CallSignal s where s.callSession.callSessionId = :callId and s.recipientUserId = :userId")
    int deleteFor(@Param("callId") Integer callId, @Param("userId") Integer userId);

    @Modifying
    @Query("delete from CallSignal s where s.expiresAt <= :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}
