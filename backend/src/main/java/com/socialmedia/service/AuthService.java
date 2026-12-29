package com.socialmedia.service;

import com.socialmedia.dto.AuthResponse;
import com.socialmedia.dto.LoginRequest;
import com.socialmedia.dto.SignupRequest;
import com.socialmedia.dto.UserResponse;
import com.socialmedia.exception.ApiException;
import com.socialmedia.model.User;
import com.socialmedia.repository.UserRepository;
import com.socialmedia.security.JwtUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String DEFAULT_AVATAR =
            "https://images.pexels.com/photos/220453/pexels-photo-220453.jpeg?auto=compress&cs=tinysrgb&w=150";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtUtils jwtUtils) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
    }

    @Transactional(readOnly = true)
    public AuthResponse authenticateUser(LoginRequest loginRequest) {
        String email = normalizeEmail(loginRequest.getEmail());
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is deactivated. Please contact administrator.");
        }

        if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        String jwt = jwtUtils.generateJwtToken(user.getEmail());
        return new AuthResponse(jwt, UserResponse.from(user));
    }

    @Transactional
    public AuthResponse registerUser(SignupRequest signUpRequest) {
        String username = signUpRequest.getUsername().trim();
        String email = normalizeEmail(signUpRequest.getEmail());

        if (userRepository.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "Username is already taken");
        }

        if (userRepository.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Email is already in use");
        }

        User user = new User();
        user.setUsername(username);
        user.setDisplayName(signUpRequest.getDisplayName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(signUpRequest.getPassword()));
        user.setAvatar(DEFAULT_AVATAR);
        user.setBio("New member of this community");

        User savedUser = userRepository.save(user);
        String jwt = jwtUtils.generateJwtToken(savedUser.getEmail());
        log.info("Registered new user id={}", savedUser.getId());

        return new AuthResponse(jwt, UserResponse.from(savedUser));
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUserByEmail(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        User user = userRepository.findByEmail(normalizeEmail(userEmail))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Account is deactivated");
        }

        return UserResponse.from(user);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
