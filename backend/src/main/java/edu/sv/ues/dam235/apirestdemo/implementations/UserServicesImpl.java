package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.dtos.ProfileUpdateDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.RegisterDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserDTO;
import edu.sv.ues.dam235.apirestdemo.dtos.UserSummaryDTO;
import edu.sv.ues.dam235.apirestdemo.entities.User;
import edu.sv.ues.dam235.apirestdemo.repositories.UserRepository;
import edu.sv.ues.dam235.apirestdemo.services.UserServices;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import edu.sv.ues.dam235.apirestdemo.utilities.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Slf4j
@Service
public class UserServicesImpl implements UserServices {

    private static final List<String> ALLOWED_ROLES =
            List.of("PACIENTE", "DOCTOR", "ENFERMERO", "LABORATORIO");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final DtoMapper dtoMapper;
    private final JwtUtil jwtUtil;

    public UserServicesImpl(UserRepository userRepository,
                            PasswordEncoder passwordEncoder,
                            DtoMapper dtoMapper,
                            JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.dtoMapper = dtoMapper;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public TokenDTO register(RegisterDTO request) {
        if (request == null) {
            return null;
        }
        String email = normalizeEmail(request.getEmail());
        if (email == null) {
            return null;
        }
        if (userRepository.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese correo ya está registrado");
        }
        String code = request.getCode() == null ? null : request.getCode().trim();
        if (code != null && !code.isEmpty() && userRepository.findByCode(code).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ese número de identificación ya está registrado");
        }
        validateBirthDate(request.getBirthDate());

        User user = new User();
        user.setFullName(request.getFullName());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(
                request.getPassword() == null || request.getPassword().isBlank()
                        ? "123456" : request.getPassword()));
        user.setRole(normalizeRole(request.getRole()));
        user.setPhone(request.getPhone());
        user.setSex(request.getSex());
        user.setBirthDate(request.getBirthDate());
        user.setCode(code == null || code.isEmpty() ? null : code);
        user.setSpecialty(request.getSpecialty());
        user.setInstitution(request.getInstitution());
        user.setAddress(request.getAddress());
        user.setServices(request.getServices());
        user.setActive(true);

        User saved;
        try {
            saved = userRepository.save(user);
        } catch (DataIntegrityViolationException e) {
            return null;
        }

        UserDTO userDto = dtoMapper.toUserDto(saved);
        UserDetails principal = new org.springframework.security.core.userdetails.User(
                saved.getEmail(), saved.getPassword(),
                List.of(new SimpleGrantedAuthority("ROLE_" + saved.getRole())));
        TokenDTO token = jwtUtil.generateToken(saved.getEmail(), principal);
        token.setRefreshToken(jwtUtil.generateRefreshToken(saved.getEmail(), principal));
        token.setRefreshExpiresIn(String.valueOf(jwtUtil.getRefreshExpirationMs()));
        token.setMsj(null);
        token.setUser(userDto);
        return token;
    }

    @Override
    public UserDTO getCurrentUser(String email) {
        if (email == null) {
            return null;
        }
        return userRepository.findByEmail(email).map(dtoMapper::toUserDto).orElse(null);
    }

    @Override
    public UserDTO updateCurrentUser(String email, ProfileUpdateDTO request) {
        if (email == null || request == null) {
            return null;
        }
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            return null;
        }
        validateBirthDate(request.getBirthDate());

        String newEmail = normalizeEmail(request.getEmail());
        if (newEmail != null && !newEmail.equals(user.getEmail())) {
            Optional<User> owner = userRepository.findByEmail(newEmail);
            if (owner.isPresent() && !owner.get().getId().equals(user.getId())) {
                return null; // 409: email belongs to another account
            }
            user.setEmail(newEmail);
        }
        if (request.getFullName() != null) {
            user.setFullName(request.getFullName());
        }
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }
        if (request.getBirthDate() != null) {
            user.setBirthDate(request.getBirthDate());
        }
        if (request.getAddress() != null) {
            user.setAddress(request.getAddress());
        }
        if (request.getServices() != null) {
            user.setServices(request.getServices());
        }

        try {
            return dtoMapper.toUserDto(userRepository.save(user));
        } catch (DataIntegrityViolationException e) {
            return null;
        }
    }

    @Override
    public List<UserSummaryDTO> searchUsers(String query, String role) {
        if (role == null || role.isBlank()) {
            return List.of();
        }
        String normalizedRole = role.trim().toUpperCase(Locale.ROOT);
        String text = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

        return userRepository.findByRoleOrderByIdAsc(normalizedRole).stream()
                .filter(user -> text.isEmpty() || matches(user, text))
                .map(dtoMapper::toUserSummaryDto)
                .toList();
    }

    @Override
    public List<UserSummaryDTO> allUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .filter(user -> Boolean.TRUE.equals(user.getActive()))
                .map(dtoMapper::toUserSummaryDto)
                .toList();
    }

    private static boolean matches(User user, String text) {
        return contains(user.getFullName(), text)
                || contains(user.getEmail(), text)
                || contains(user.getCode(), text)
                || contains(user.getSpecialty(), text);
    }

    private static boolean contains(String value, String text) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(text);
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "PACIENTE";
        }
        String upper = role.trim().toUpperCase(Locale.ROOT);
        return ALLOWED_ROLES.contains(upper) ? upper : "PACIENTE";
    }

    private static void validateBirthDate(String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        try {
            LocalDate date = LocalDate.parse(value.trim());
            if (date.isAfter(LocalDate.now()) || date.getYear() < 1900) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Escribe una fecha de nacimiento válida");
            }
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Escribe una fecha de nacimiento válida");
        }
    }
}
