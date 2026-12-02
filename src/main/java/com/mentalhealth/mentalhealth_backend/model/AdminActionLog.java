package com.mentalhealth.mentalhealth_backend.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** Maps ADMIN_ACTION_LOG: one row for every change an admin makes (who, what, to which record, when). */
@Entity
@Table(name = "ADMIN_ACTION_LOG")
public class AdminActionLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "logId")
    private Integer logId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "adminUserId", nullable = false)
    private User admin;

    /** e.g. VerifyTherapist, RevokeVerification, SuspendUser, RestoreUser */
    @Column(name = "actionType", nullable = false, length = 100)
    private String actionType;

    @Column(name = "targetTable", length = 50)
    private String targetTable;

    @Column(name = "targetRecordId")
    private Integer targetRecordId;

    @Column(name = "actionDetails", columnDefinition = "TEXT")
    private String actionDetails;

    @Column(name = "createdAt")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Integer getLogId() { return logId; }
    public User getAdmin() { return admin; }
    public void setAdmin(User admin) { this.admin = admin; }
    public String getActionType() { return actionType; }
    public void setActionType(String actionType) { this.actionType = actionType; }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = targetTable; }
    public Integer getTargetRecordId() { return targetRecordId; }
    public void setTargetRecordId(Integer targetRecordId) { this.targetRecordId = targetRecordId; }
    public String getActionDetails() { return actionDetails; }
    public void setActionDetails(String actionDetails) { this.actionDetails = actionDetails; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
