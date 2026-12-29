package com.socialmedia.service;

import com.socialmedia.dto.AuthResponse;
import com.socialmedia.dto.LoginRequest;
import com.socialmedia.dto.SignupRequest;
import com.socialmedia.exception.ApiException;
import com.socialmedia.model.User;
import com.socialmedia.repository.UserRepository;
import com.socialmedia.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtils jwtUtils;

    @InjectMocks
    private AuthService authService;

    private User activeUser;

    @BeforeEach
    void setUp() {
        activeUser = new User("alice", "Alice Doe", "alice@example.com", "hashed-pw");
        activeUser.setId(1L);
        activeUser.setActive(true);
    }

    @Test
    void registerUserNormalizesEmailAndHashesPassword() {
        SignupRequest request = new SignupRequest(" alice ", " Alice Doe ", "ALICE@Example.com ", "secret123");
        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });
        when(jwtUtils.generateJwtToken("alice@example.com")).thenReturn("jwt-token");

        AuthResponse response = authService.registerUser(request);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getEmail()).isEqualTo("alice@example.com");
        assertThat(captor.getValue().getUsername()).isEqualTo("alice");
        assertThat(captor.getValue().getPassword()).isEqualTo("bcrypt-hash");
        assertThat(response.getToken()).isEqualTo("jwt-token");
        assertThat(response.getUser().email()).isEqualTo("alice@example.com");
    }

    @Test
    void registerUserRejectsDuplicateUsernameAndEmailWithConflict() {
        SignupRequest request = new SignupRequest("alice", "Alice", "alice@example.com", "secret123");
        when(userRepository.existsByUsername("alice")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerUser(request))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);

        when(userRepository.existsByUsername("alice")).thenReturn(false);
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerUser(request))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void authenticateUserHandlesWrongPasswordAndInactiveAccount() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("wrong", "hashed-pw")).thenReturn(false);

        assertThatThrownBy(() -> authService.authenticateUser(new LoginRequest("alice@example.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        activeUser.setActive(false);
        assertThatThrownBy(() -> authService.authenticateUser(new LoginRequest("alice@example.com", "secret")))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void authenticateUserSuccessReturnsJwtAndUserResponse() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("secret", "hashed-pw")).thenReturn(true);
        when(jwtUtils.generateJwtToken("alice@example.com")).thenReturn("jwt-ok");

        AuthResponse response = authService.authenticateUser(new LoginRequest("ALICE@example.com", "secret"));
        assertThat(response.getToken()).isEqualTo("jwt-ok");
        assertThat(response.getType()).isEqualTo("Bearer");
        assertThat(response.getUser().id()).isEqualTo(1L);
    }
}
