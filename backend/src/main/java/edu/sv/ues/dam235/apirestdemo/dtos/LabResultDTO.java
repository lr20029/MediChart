package edu.sv.ues.dam235.apirestdemo.dtos;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LabResultDTO {
    private String status;

    @Size(max = 500, message = "El resultado no puede superar los 500 caracteres")
    private String note;
}
