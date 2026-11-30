package edu.sv.ues.dam235.apirestdemo.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Cuerpo esperado por POST lab-orders. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LabOrderCreateDTO {

    @NotNull(message = "El paciente es obligatorio")
    private Integer patientId;

    @NotBlank(message = "El examen es obligatorio")
    @Size(max = 150, message = "El examen no puede superar los 150 caracteres")
    private String examName;

    @Size(max = 500, message = "La nota no puede superar los 500 caracteres")
    private String note;
}
