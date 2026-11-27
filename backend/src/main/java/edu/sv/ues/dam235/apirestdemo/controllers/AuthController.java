package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.LoginDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.RefreshRequestDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;
import edu.sv.ues.dam235.apirestdemo.services.AuthServices;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthServices authServices;

    public AuthController(AuthServices authServices) {
        this.authServices = authServices;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenDTO> login(@RequestBody LoginDTO authRequest) {
        try {
            TokenDTO token = authServices.login(authRequest.getUser(), authRequest.getPass());
            if (token == null) {
                return ResponseEntity.status(401).build();
            }
            return ResponseEntity.ok(token);
        } catch (Exception e) {
            log.error("Login error", e);
            return ResponseEntity.status(401).build();
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenDTO> refresh(@RequestBody RefreshRequestDTO request) {
        try {
            String refreshToken = request == null ? null : request.getRefreshToken();
            TokenDTO token = authServices.refresh(stripBearer(refreshToken));
            if (token == null) {
                return ResponseEntity.status(401).build();
            }
            return ResponseEntity.ok(token);
        } catch (Exception e) {
            log.error("Refresh error", e);
            return ResponseEntity.status(401).build();
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
            @RequestBody(required = false) RefreshRequestDTO request) {
        try {
            String token = stripBearer(authorizationHeader);
            String refreshToken = request == null ? null : stripBearer(request.getRefreshToken());
            authServices.logout(token, refreshToken);
            return ResponseEntity.ok().build();
        } catch (Exception e) {
            log.error("Logout error", e);
            return ResponseEntity.status(500).build();
        }
    }

    private static String stripBearer(String value) {
        if (value != null && value.startsWith("Bearer ")) {
            return value.substring(7);
        }
        return value;
    }
}
