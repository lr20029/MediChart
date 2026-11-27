package edu.sv.ues.dam235.apirestdemo.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TokenDTO {
    private String token;
    private String expireIn;
    private String msj;
    private UserDTO user;
    private String refreshToken;
    private String refreshExpiresIn;
}
