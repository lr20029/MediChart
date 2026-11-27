package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** USER_SUMMARY shape used by the doctor/patient/lab pickers. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserSummaryDTO {
    private Integer id;
    private String fullName;
    private String email;
    private String phone;
    private String code;
    private String role;
    private String specialty;
    private String institution;
    private String address;
    private String services;
}
