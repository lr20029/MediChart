package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.UserSummaryDTO;
import edu.sv.ues.dam235.apirestdemo.services.UserServices;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Doctor picker for appointment/history screens. */
@RestController
@RequestMapping("/doctors")
public class DoctorsController {

    private final UserServices userServices;

    public DoctorsController(UserServices userServices) {
        this.userServices = userServices;
    }

    @GetMapping
    public ResponseEntity<List<UserSummaryDTO>> doctors(
            @RequestParam(required = false) String query) {
        return ResponseEntity.ok(userServices.searchUsers(query, "DOCTOR"));
    }
}
