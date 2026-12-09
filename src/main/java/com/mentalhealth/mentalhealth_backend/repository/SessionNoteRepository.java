package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.mentalhealth.mentalhealth_backend.model.SessionNote;

public interface SessionNoteRepository extends JpaRepository<SessionNote, Integer> {

    @Query("select n from SessionNote n where n.appointment.appointmentId = :appointmentId")
    Optional<SessionNote> findForAppointment(@Param("appointmentId") Integer appointmentId);

    /** Every note about one patient, newest session first. */
    @Query("select n from SessionNote n where n.client.userId = :clientId"
            + " order by n.appointment.scheduledTime desc, n.notesId desc")
    List<SessionNote> findForClient(@Param("clientId") Integer clientId);

    /** All notes, for the admin's list of patients who have notes (only counted, never read there). */
    @Query("select n from SessionNote n order by n.createdAt desc")
    List<SessionNote> findAllNewestFirst();
}
