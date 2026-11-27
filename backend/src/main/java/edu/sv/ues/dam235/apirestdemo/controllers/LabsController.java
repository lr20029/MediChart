package edu.sv.ues.dam235.apirestdemo.controllers;

import edu.sv.ues.dam235.apirestdemo.dtos.UserSummaryDTO;
import edu.sv.ues.dam235.apirestdemo.services.UserServices;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Laboratory directory; uses the same shared search as doctors/patients. */
@RestController
@RequestMapping("/labs")
public class LabsController {

    private final UserServices userServices;

    public LabsController(UserServices userServices) {
        this.userServices = userServices;
    }

    @GetMapping
    public ResponseEntity<List<UserSummaryDTO>> labs() {
        return ResponseEntity.ok(userServices.searchUsers(null, "LABORATORIO"));
    }
}
