package com.pharmasync.hq.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        PasswordEncoder delegate = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        return new CachingVerificationPasswordEncoder(delegate);
    }

    private static class CachingVerificationPasswordEncoder implements PasswordEncoder {
        private final PasswordEncoder delegate;
        private final Map<String, byte[]> verifiedSha256Cache = new ConcurrentHashMap<>();

        private CachingVerificationPasswordEncoder(PasswordEncoder delegate) {
            this.delegate = delegate;
        }

        @Override
        public String encode(CharSequence rawPassword) {
            return delegate.encode(rawPassword);
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            if (rawPassword == null || encodedPassword == null) {
                return false;
            }
            byte[] candidateDigest = sha256(rawPassword.toString());
            byte[] cachedDigest = verifiedSha256Cache.get(encodedPassword);
            if (cachedDigest != null && MessageDigest.isEqual(cachedDigest, candidateDigest)) {
                return true;
            }
            boolean matched = delegate.matches(rawPassword, encodedPassword);
            if (matched && verifiedSha256Cache.size() < 256) {
                verifiedSha256Cache.put(encodedPassword, candidateDigest);
            }
            return matched;
        }

        private static byte[] sha256(String input) {
            try {
                return MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    @Bean
    public UserDetailsService userDetailsService(HqSecurityProperties props, PasswordEncoder encoder) {
        List<UserDetails> users = new ArrayList<>();
        users.add(User.withUsername(props.getAdminUsername())
                .password(encoder.encode(props.getAdminPassword()))
                .roles("HQ_ADMIN")
                .build());

        for (HqSecurityProperties.BranchCredential branch : props.getBranches()) {
            users.add(User.withUsername(branch.getUsername())
                    .password(encoder.encode(branch.getPassword()))
                    .roles("BRANCH_DEVICE")
                    .build());
        }
        return new InMemoryUserDetailsManager(users);
    }

    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, ObjectMapper objectMapper) throws Exception {
        return http
                .securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/sync/**").hasRole("BRANCH_DEVICE")
                        .anyRequest().hasRole("HQ_ADMIN")
                )
                .httpBasic(basic -> basic.authenticationEntryPoint((req, res, ex) ->
                        writeProblem(res, req, objectMapper, HttpStatus.UNAUTHORIZED,
                                "Authentication Required", ex.getMessage())))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) ->
                                writeProblem(res, req, objectMapper, HttpStatus.UNAUTHORIZED,
                                        "Authentication Required", authEx.getMessage()))
                        .accessDeniedHandler((req, res, accessEx) ->
                                writeProblem(res, req, objectMapper, HttpStatus.FORBIDDEN,
                                        "Access Denied", accessEx.getMessage()))
                )
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/actuator/health/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**",
                                "/error",
                                "/favicon.ico"
                        ).permitAll()
                        .requestMatchers("/actuator/**").hasRole("HQ_ADMIN")
                        .anyRequest().hasRole("HQ_ADMIN")
                )
                .httpBasic(Customizer.withDefaults())
                .formLogin(form -> form.defaultSuccessUrl("/", true))
                .build();
    }

    private void writeProblem(
            HttpServletResponse response,
            HttpServletRequest request,
            ObjectMapper objectMapper,
            HttpStatus status,
            String title,
            String detail
    ) throws IOException {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), problem);
    }
}
