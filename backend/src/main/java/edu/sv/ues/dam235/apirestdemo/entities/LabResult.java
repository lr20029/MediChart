package edu.sv.ues.dam235.apirestdemo.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Data;

/** Resultado de laboratorio guardado como par clave-valor. */
@Data
@Entity
@Table(name = "medichart_lab_results", indexes = {
        @Index(name = "idx_lab_result_order", columnList = "order_id")
})
public class LabResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "order_id", nullable = false)
    private Integer orderId;

    @Column(name = "result_key", length = 100, nullable = false)
    private String key;

    @Column(name = "result_value", length = 300, nullable = false)
    private String value;
}
