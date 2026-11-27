package edu.sv.ues.dam235.apirestdemo.implementations;

import edu.sv.ues.dam235.apirestdemo.configs.CustomerDetailServices;
import edu.sv.ues.dam235.apirestdemo.dtos.TokenDTO;
import edu.sv.ues.dam235.apirestdemo.entities.User;
import edu.sv.ues.dam235.apirestdemo.repositories.UserRepository;
import edu.sv.ues.dam235.apirestdemo.services.AuthServices;
import edu.sv.ues.dam235.apirestdemo.utilities.DtoMapper;
import edu.sv.ues.dam235.apirestdemo.utilities.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class AuthServicesImpl implements AuthServices {

    private final AuthenticationManager authenticationManager;
    private final CustomerDetailServices customerDetailServices;
    private final UserRepository userRepository;
    private final DtoMapper dtoMapper;
    private final JwtUtil jwtUtil;

    public AuthServicesImpl(AuthenticationManager authenticationManager,
                            CustomerDetailServices customerDetailServices,
                            UserRepository userRepository,
                            DtoMapper dtoMapper,
                            JwtUtil jwtUtil) {
        this.authenticationManager = authenticationManager;
        this.customerDetailServices = customerDetailServices;
        this.userRepository = userRepository;
        this.dtoMapper = dtoMapper;
        this.jwtUtil = jwtUtil;
    }

    @Override
    public TokenDTO login(String user, String pass) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(user, pass)
            );
            if (!authentication.isAuthenticated()) {
                return null;
            }
            User userEntity = userRepository.findByEmail(user).orElse(null);
            if (userEntity == null || !Boolean.TRUE.equals(userEntity.getActive())) {
                return null;
            }
            UserDetails principal = (UserDetails) authentication.getPrincipal();
            TokenDTO token = jwtUtil.generateToken(user, principal);
            token.setRefreshToken(jwtUtil.generateRefreshToken(user, principal));
            token.setRefreshExpiresIn(String.valueOf(jwtUtil.getRefreshExpirationMs()));
            token.setMsj(null);
            token.setUser(dtoMapper.toUserDto(userEntity));
            return token;
        } catch (BadCredentialsException e) {
            return null;
        } catch (Exception e) {
            log.error("Login failed", e);
            return null;
        }
    }

    @Override
    public TokenDTO refresh(String refreshToken) {
        if (!jwtUtil.validateRefreshToken(refreshToken)) {
            return null;
        }
        String email = jwtUtil.extractUsername(refreshToken);
        User userEntity = userRepository.findByEmail(email).orElse(null);
        if (userEntity == null || !Boolean.TRUE.equals(userEntity.getActive())) {
            return null;
        }
        UserDetails principal = customerDetailServices.loadUserByUsername(email);
        TokenDTO token = jwtUtil.generateToken(email, principal);
        token.setRefreshToken(jwtUtil.generateRefreshToken(email, principal));
        token.setRefreshExpiresIn(String.valueOf(jwtUtil.getRefreshExpirationMs()));
        token.setMsj(null);
        token.setUser(dtoMapper.toUserDto(userEntity));
        return token;
    }

    @Override
    public void logout(String token, String refreshToken) {
        jwtUtil.invalidateToken(token);
        jwtUtil.invalidateToken(refreshToken);
    }
}
