package edu.sv.ues.dam235.apirestdemo.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Un resultado de laboratorio: clave y valor, por ejemplo HgA1C = 7%. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LabResultItemDTO {

    @NotBlank(message = "La clave del resultado es obligatoria")
    @Size(max = 100, message = "La clave no puede superar los 100 caracteres")
    private String key;

    @NotBlank(message = "El valor del resultado es obligatorio")
    @Size(max = 300, message = "El valor no puede superar los 300 caracteres")
    private String value;
}
