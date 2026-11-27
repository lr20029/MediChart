package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;

public interface AuthServices {

    /** Returns null when credentials are invalid or the account is inactive. */
    TokenDTO login(String user, String pass);

    void logout(String token);
}
