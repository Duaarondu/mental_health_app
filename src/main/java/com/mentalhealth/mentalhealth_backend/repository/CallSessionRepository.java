package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.CallSession;
import com.mentalhealth.mentalhealth_backend.model.CallStatus;

public interface CallSessionRepository extends JpaRepository<CallSession, Integer> {

    @Query("select c from CallSession c where c.appointment.appointmentId = :appointmentId")
    Optional<CallSession> findByAppointmentId(@Param("appointmentId") Integer appointmentId);

    @Query("select c from CallSession c where c.status in :statuses")
    List<CallSession> findWithStatus(@Param("statuses") List<CallStatus> statuses);
}
