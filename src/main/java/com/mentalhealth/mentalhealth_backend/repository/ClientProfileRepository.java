package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.mentalhealth.mentalhealth_backend.model.ClientProfile;

public interface ClientProfileRepository extends JpaRepository<ClientProfile, Integer> {

    /** Every open crisis alert, newest first. */
    @Query("select p from ClientProfile p where p.isCrisisActive = true order by p.crisisRaisedAt desc")
    List<ClientProfile> findOpenAlerts();
}
