package com.mentalhealth.mentalhealth_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.mentalhealth.mentalhealth_backend.model.AdminActionLog;

public interface AdminActionLogRepository extends JpaRepository<AdminActionLog, Integer> {

    /** The 100 most recent admin actions, newest first. */
    List<AdminActionLog> findTop100ByOrderByCreatedAtDescLogIdDesc();
}
