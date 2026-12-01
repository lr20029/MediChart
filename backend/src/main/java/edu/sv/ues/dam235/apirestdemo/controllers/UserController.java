package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.ProfileUpdateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.RegisterDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserSummaryDTO;
import edu.sv.ues.dam235.apirestdemo.services.UserServices;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/users")
public class UserController {

    private final UserServices userServices;

    public UserController(UserServices userServices) {
        this.userServices = userServices;
    }

    @PostMapping("/register")
    public ResponseEntity<TokenDTO> register(@Valid @RequestBody RegisterDTO request) {
        try {
            TokenDTO created = userServices.register(request);
            if (created == null) {
                return ResponseEntity.status(409).build();
            }
            return ResponseEntity.status(201).body(created);
        } catch (ResponseStatusException e) {
            throw e; // 409 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Register error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @GetMapping("/all")
    public ResponseEntity<List<UserSummaryDTO>> allUsers() {
        return ResponseEntity.ok(userServices.allUsers());
    }

    @GetMapping("/me")
    public ResponseEntity<UserDTO> me() {
        try {
            UserDTO user = userServices.getCurrentUser(currentEmail());
            if (user == null) {
                return ResponseEntity.status(404).build();
            }
            return ResponseEntity.ok(user);
        } catch (Exception e) {
            log.error("Profile lookup error", e);
            return ResponseEntity.status(500).build();
        }
    }

    @PutMapping("/me")
    public ResponseEntity<UserDTO> updateMe(@Valid @RequestBody ProfileUpdateDTO request) {
        try {
            UserDTO updated = userServices.updateCurrentUser(currentEmail(), request);
            if (updated == null) {
                return ResponseEntity.status(409).build();
            }
            return ResponseEntity.ok(updated);
        } catch (ResponseStatusException e) {
            throw e; // 400/409 must keep the JSON message from ApiExceptionHandler.
        } catch (Exception e) {
            log.error("Profile update error", e);
            return ResponseEntity.status(500).build();
        }
    }

    /** The JWT filter stores the e-mail as the principal name. */
    private String currentEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication == null ? null : authentication.getName();
    }
}
