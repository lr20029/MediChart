package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Shape returned by every user endpoint. Password is never included. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserDTO {
    private Integer id;
    private String fullName;
    private String email;
    private String phone;
    private String sex;
    private String birthDate;
    private String code;
    private String bloodType;
    private String specialty;
    private String institution;
    private String role;
    private Boolean active;
    private String address;
    private String services;
}
