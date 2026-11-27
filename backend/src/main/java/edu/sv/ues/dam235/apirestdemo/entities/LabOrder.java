package edu.sv.ues.dam235.apirestdemo.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "medichart_lab_orders", indexes = {
        @Index(name = "idx_lab_patient_time", columnList = "patient_id, created_at"),
        @Index(name = "idx_lab_doctor", columnList = "ordered_by_id"),
        @Index(name = "idx_lab_status", columnList = "status")
})
public class LabOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "patient_id", nullable = false)
    private Integer patientId;

    /** Id del medico que ordeno el examen. */
    @Column(name = "ordered_by_id", nullable = false)
    private Integer orderedById;

    @Column(name = "exam_name", length = 150, nullable = false)
    private String examName;

    @Column(name = "status", length = 30, nullable = false)
    private String status;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "lab_name", length = 150)
    private String labName;

    /** Epoch millis. */
    @Column(name = "created_at", nullable = false)
    private long createdAt;

    /** True when the patient authorized this order for the lab. */
    @Column(name = "authorized", nullable = false)
    private boolean authorized;

    /** Epoch millis, used for optimistic concurrency on authorize/result. */
    @Column(name = "updated_at", nullable = false)
    private long updatedAt;

    @PrePersist
    private void onCreate() {
        if (updatedAt == 0) {
            updatedAt = createdAt;
        }
    }

    @PreUpdate
    private void onUpdate() {
        updatedAt = System.currentTimeMillis();
    }
}
