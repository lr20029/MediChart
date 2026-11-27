package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;

public interface AuthServices {

    /** Returns null when credentials are invalid or the account is inactive. */
    TokenDTO login(String user, String pass);

    /** Returns null when the refresh token is invalid or the account is inactive. */
    TokenDTO refresh(String refreshToken);

    void logout(String token, String refreshToken);
}
