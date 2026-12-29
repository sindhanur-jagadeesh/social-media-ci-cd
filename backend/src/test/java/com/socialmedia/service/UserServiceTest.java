package com.socialmedia.service;

import com.socialmedia.dto.UpdateProfileRequest;
import com.socialmedia.dto.UserResponse;
import com.socialmedia.exception.ApiException;
import com.socialmedia.model.User;
import com.socialmedia.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = new User("alice", "Alice", "alice@example.com", "pw1");
        alice.setId(1L);
        bob = new User("bob", "Bob", "bob@example.com", "pw2");
        bob.setId(2L);
    }

    @Test
    void followAndUnfollowAreIdempotentAndPreservePassword() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(userRepository.findByEmail("bob@example.com")).thenReturn(Optional.of(bob));

        UserResponse afterFollow = userService.followUser("alice@example.com", "bob@example.com");
        assertThat(afterFollow.followers()).isEqualTo(1);
        assertThat(alice.getFollowing()).containsExactly(2L);
        assertThat(bob.getPassword()).isEqualTo("pw2");

        // Second follow should not double increment
        UserResponse afterDuplicateFollow = userService.followUser("alice@example.com", "bob@example.com");
        assertThat(afterDuplicateFollow.followers()).isEqualTo(1);

        UserResponse afterUnfollow = userService.unfollowUser("alice@example.com", "bob@example.com");
        assertThat(afterUnfollow.followers()).isEqualTo(0);
        assertThat(alice.getFollowing()).isEmpty();
    }

    @Test
    void preventSelfFollowAndRejectInvalidId() {
        assertThatThrownBy(() -> userService.followUser("alice@example.com", "ALICE@example.com"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThatThrownBy(() -> userService.getUserById("not-a-number"))
                .isInstanceOf(ApiException.class)
                .extracting(ex -> ((ApiException) ex).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void updateUserUpdatesOnlyProfileFields() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setDisplayName("Alice Updated");
        request.setBio("Backend engineer");
        request.setLocation("Bengaluru");

        UserResponse updated = userService.updateUser("alice@example.com", request);

        assertThat(updated.displayName()).isEqualTo("Alice Updated");
        assertThat(updated.bio()).isEqualTo("Backend engineer");
        assertThat(updated.location()).isEqualTo("Bengaluru");
        assertThat(alice.getPassword()).isEqualTo("pw1");
    }
}
