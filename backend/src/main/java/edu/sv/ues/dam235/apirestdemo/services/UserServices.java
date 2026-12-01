package edu.sv.ues.dam235.apirestdemo.services;

import edu.sv.ues.dam235.apirestdemo.dtos.ProfileUpdateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.RegisterDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserSummaryDTO;

import java.util.List;

public interface UserServices {

    /** Returns a ready-to-use token (with the new user) or null when the email exists. */
    TokenDTO register(RegisterDTO request);

    UserDTO getCurrentUser(String email);

    /** Returns null when the user does not exist or the email belongs to somebody else. */
    UserDTO updateCurrentUser(String email, ProfileUpdateDTO request);

    /** Shared search for doctors/patients/labs; blank query returns the whole role. */
    List<UserSummaryDTO> searchUsers(String query, String role);

    /** Todo el catálogo activo, para que la app pueda trabajar sin conexión. */
    List<UserSummaryDTO> allUsers();
}
