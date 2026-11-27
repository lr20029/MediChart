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
public class RegisterDTO {
    @NotBlank(message = "Escribe tu nombre completo")
    private String fullName;

    @NotBlank(message = "Escribe tu correo electrónico")
    @Email(message = "Escribe un correo válido")
    private String email;

    @NotBlank(message = "Escribe tu contraseña")
    private String password;

    @NotBlank(message = "Escribe un teléfono válido")
    @Pattern(regexp = "^(?=(?:.*\\d){7,15}$)[+]?[0-9 ()\\-]{7,25}$",
            message = "Escribe un teléfono válido (7 a 15 dígitos)")
    private String phone;

    private String role;
    private String sex;

    @Pattern(regexp = "^$|\\d{4}-\\d{2}-\\d{2}$",
            message = "Escribe una fecha de nacimiento válida")
    private String birthDate;

    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9 .\\-]{3,}$",
            message = "Escribe una identificación profesional válida")
    private String code;

    private String specialty;
    private String institution;
    private String address;
    private String services;
}
