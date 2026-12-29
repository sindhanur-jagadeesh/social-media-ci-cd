package com.socialmedia.controller;

import com.socialmedia.dto.PublicUserResponse;
import com.socialmedia.dto.UpdateProfileRequest;
import com.socialmedia.dto.UserResponse;
import com.socialmedia.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Public user discovery, profile updates, and follow relationships")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "List all active users (public profile fields only)")
    public ResponseEntity<List<PublicUserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Get an active user's public profile by numeric ID")
    public ResponseEntity<PublicUserResponse> getUserById(@PathVariable String userId) {
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    @GetMapping("/email/{email}")
    @Operation(summary = "Get an active user's public profile by email address")
    public ResponseEntity<PublicUserResponse> getUserByEmail(@PathVariable String email) {
        return ResponseEntity.ok(userService.getUserByEmail(email));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update the authenticated user's private profile fields")
    public ResponseEntity<UserResponse> updateUser(@Valid @RequestBody UpdateProfileRequest updatedUser,
                                                   Authentication authentication) {
        return ResponseEntity.ok(userService.updateUser(authentication.getName(), updatedUser));
    }

    @PostMapping("/follow/{identifier}")
    @Operation(summary = "Follow another user by username, numeric ID, or email")
    public ResponseEntity<PublicUserResponse> followUser(@PathVariable String identifier, Authentication authentication) {
        return ResponseEntity.ok(userService.followUser(authentication.getName(), identifier));
    }

    @DeleteMapping("/follow/{identifier}")
    @Operation(summary = "Unfollow a user by username, numeric ID, or email")
    public ResponseEntity<PublicUserResponse> unfollowUser(@PathVariable String identifier, Authentication authentication) {
        return ResponseEntity.ok(userService.unfollowUser(authentication.getName(), identifier));
    }

    @GetMapping("/search")
    @Operation(summary = "Search active users by username or display name (public profile fields only)")
    public ResponseEntity<List<PublicUserResponse>> searchUsers(@RequestParam String query) {
        return ResponseEntity.ok(userService.searchUsers(query));
    }
}
