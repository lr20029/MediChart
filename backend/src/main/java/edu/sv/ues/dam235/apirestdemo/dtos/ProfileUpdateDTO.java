package edu.sv.ues.dam235.apirestdemo.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProfileUpdateDTO {
    private String fullName;

    @NotBlank(message = "Escribe tu correo electrónico")
    @Email(message = "Escribe un correo válido")
    private String email;

    @NotBlank(message = "Escribe un teléfono válido")
    @Pattern(regexp = "^(?=(?:.*\\d){7,15}$)[+]?[0-9 ()\\-]{7,25}$",
            message = "Escribe un teléfono válido (7 a 15 dígitos)")
    private String phone;

    @Pattern(regexp = "^$|\\d{4}-\\d{2}-\\d{2}$",
            message = "Escribe una fecha de nacimiento válida")
    private String birthDate;
    private String address;
    private String services;
}
