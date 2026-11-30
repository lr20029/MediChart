package edu.sv.ues.dam235.apirestdemo.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Cuerpo esperado por PUT /lab-orders/{id}/results. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LabResultsDTO {

    @Valid
    @NotEmpty(message = "Registra al menos un resultado")
    private List<LabResultItemDTO> results;
}
