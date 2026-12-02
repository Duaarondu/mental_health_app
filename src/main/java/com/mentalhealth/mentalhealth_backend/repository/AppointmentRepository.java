package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.mentalhealth.mentalhealth_backend.model.Appointment;
import com.mentalhealth.mentalhealth_backend.model.AppointmentStatus;

public interface AppointmentRepository extends JpaRepository<Appointment, Integer> {

    /** Locks the appointment row until the transaction ends, so two people joining a call at the
     *  same moment can't both create a call for it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.appointmentId = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Integer id);

    @Query("select a from Appointment a where a.client.userId = :clientId order by a.scheduledTime")
    List<Appointment> findForClient(@Param("clientId") Integer clientId);

    @Query("select a from Appointment a where a.therapist.userId = :therapistId order by a.scheduledTime")
    List<Appointment> findForTherapist(@Param("therapistId") Integer therapistId);

    @Query("select a from Appointment a where a.therapist.userId = :therapistId and a.status = :status")
    List<Appointment> findForTherapistWithStatus(@Param("therapistId") Integer therapistId,
            @Param("status") AppointmentStatus status);

    @Query("select a from Appointment a where a.client.userId = :clientId and a.status = :status")
    List<Appointment> findForClientWithStatus(@Param("clientId") Integer clientId,
            @Param("status") AppointmentStatus status);

    /** True if the client has a scheduled or completed (not cancelled) session with this therapist. */
    @Query("select count(a) > 0 from Appointment a where a.client.userId = :clientId and a.therapist.userId = :therapistId"
            + " and a.status <> :cancelled")
    boolean existsActiveBetween(@Param("clientId") Integer clientId, @Param("therapistId") Integer therapistId,
            @Param("cancelled") AppointmentStatus cancelled);
}
