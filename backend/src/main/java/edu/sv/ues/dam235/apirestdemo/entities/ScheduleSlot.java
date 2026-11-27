package edu.sv.ues.dam235.apirestdemo.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;

/** A doctor's availability window (epoch millis). */
@Data
@Entity
@Table(name = "medichart_schedule_slots", indexes = {
        @Index(name = "idx_slot_doctor_time", columnList = "doctor_id, start_at")
})
public class ScheduleSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "doctor_id", nullable = false)
    private Integer doctorId;

    @Column(name = "start_at", nullable = false)
    private long startAt;

    @Column(name = "end_at", nullable = false)
    private long endAt;

    @Column(name = "status", length = 30, nullable = false)
    private String status = "DISPONIBLE";
}
