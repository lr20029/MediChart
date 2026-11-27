package edu.sv.ues.dam235.apirestdemo.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;

@Data
@Entity
@Table(name = "medichart_appointments", indexes = {
        @Index(name = "idx_appt_staff_time", columnList = "staff_id, scheduled_at"),
        @Index(name = "idx_appt_patient_time", columnList = "patient_id, scheduled_at")
})
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "patient_id", nullable = false)
    private Integer patientId;

    @Column(name = "staff_id", nullable = false)
    private Integer staffId;

    /** Epoch millis. */
    @Column(name = "scheduled_at", nullable = false)
    private long scheduledAt;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "place", length = 255)
    private String place;

    @Column(name = "status", length = 30, nullable = false)
    private String status;
}
