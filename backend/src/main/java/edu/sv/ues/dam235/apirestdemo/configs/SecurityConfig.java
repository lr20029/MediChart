package edu.sv.ues.dam235.apirestdemo.configs;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtFilter jwtFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    protected SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity) throws Exception {

        httpSecurity
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/login",
                                "/auth/refresh",
                                "/users/register",
                                "/swagger-ui/*", "/swagger-ui/**", "/v3/*", "/v3/**",
                                "/v3/api-docs/swagger-config")
                        .permitAll()
                        // Coarse, path-level role gates. Ownership/type rules and the
                        // exact Spanish 403 messages stay in the services (they need the
                        // authenticated user id and/or the request body).
                        // POST medical-records and PUT .../result are left to the service so
                        // forbidden roles receive the documented JSON message too.
                        .requestMatchers(HttpMethod.POST, "/medical-records").authenticated()
                        .requestMatchers(HttpMethod.POST, "/lab-orders").authenticated()
                        .requestMatchers(HttpMethod.PUT, "/lab-orders/*/result",
                                "/lab-orders/*/results").authenticated()
                        .requestMatchers("/medical-records", "/medical-records/**")
                        .hasAnyRole("PACIENTE", "DOCTOR", "ENFERMERO")
                        .requestMatchers(HttpMethod.GET, "/schedules", "/schedules/**")
                        .hasAnyRole("PACIENTE", "DOCTOR", "ENFERMERO")
                        .requestMatchers(HttpMethod.POST, "/schedules", "/schedules/**")
                        .hasAnyRole("DOCTOR")
                        .requestMatchers(HttpMethod.DELETE, "/schedules", "/schedules/**")
                        .hasAnyRole("DOCTOR")
                        .requestMatchers("/doctors", "/doctors/**",
                                "/patients", "/patients/**",
                                "/labs", "/labs/**",
                                "/appointments", "/appointments/**",
                                "/lab-orders", "/lab-orders/**",
                                "/users", "/users/**")
                        .authenticated()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(403);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            response.getWriter().write(
                                    "{\"message\":\"No tienes permiso para acceder a este recurso\"}");
                        }));

        httpSecurity.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return httpSecurity.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
}
