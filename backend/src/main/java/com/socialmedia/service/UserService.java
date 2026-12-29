package com.socialmedia.service;

import com.socialmedia.dto.UpdateProfileRequest;
import com.socialmedia.dto.UserResponse;
import com.socialmedia.exception.ApiException;
import com.socialmedia.model.User;
import com.socialmedia.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAllActiveUsers().stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(String id) {
        Long parsedId;
        try {
            parsedId = Long.valueOf(id);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid user ID format");
        }

        User user = userRepository.findById(parsedId)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email) {
        User user = userRepository.findByEmail(normalizeEmail(email))
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> searchUsers(String query) {
        if (query == null || query.trim().isEmpty()) {
            return List.of();
        }
        return userRepository.searchUsers(query.trim()).stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse updateUser(String userEmail, UpdateProfileRequest updatedUser) {
        User user = userRepository.findByEmail(normalizeEmail(userEmail))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        if (updatedUser.getDisplayName() != null && !updatedUser.getDisplayName().trim().isEmpty()) {
            user.setDisplayName(updatedUser.getDisplayName().trim());
        }
        if (updatedUser.getBio() != null) {
            user.setBio(updatedUser.getBio());
        }
        if (updatedUser.getLocation() != null) {
            user.setLocation(updatedUser.getLocation());
        }
        if (updatedUser.getWebsite() != null) {
            user.setWebsite(updatedUser.getWebsite());
        }
        if (updatedUser.getAvatar() != null && !updatedUser.getAvatar().trim().isEmpty()) {
            user.setAvatar(updatedUser.getAvatar());
        }
        if (updatedUser.getProfession() != null) {
            user.setProfession(updatedUser.getProfession());
        }
        if (updatedUser.getBirthDate() != null) {
            user.setBirthDate(updatedUser.getBirthDate());
        }

        User savedUser = userRepository.save(user);
        return UserResponse.from(savedUser);
    }

    @Transactional
    public UserResponse followUser(String followerEmail, String followeeEmail) {
        String normalizedFollower = normalizeEmail(followerEmail);
        String normalizedFollowee = normalizeEmail(followeeEmail);

        if (normalizedFollower.equals(normalizedFollowee)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Users cannot follow themselves");
        }

        User follower = userRepository.findByEmail(normalizedFollower)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));
        User followee = userRepository.findByEmail(normalizedFollowee)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User to follow not found"));

        if (!follower.getFollowing().contains(followee.getId())) {
            follower.getFollowing().add(followee.getId());
            followee.setFollowers(followee.getFollowers() + 1);
            userRepository.save(follower);
            userRepository.save(followee);
        }

        return UserResponse.from(followee);
    }

    @Transactional
    public UserResponse unfollowUser(String followerEmail, String followeeEmail) {
        String normalizedFollower = normalizeEmail(followerEmail);
        String normalizedFollowee = normalizeEmail(followeeEmail);

        User follower = userRepository.findByEmail(normalizedFollower)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));
        User followee = userRepository.findByEmail(normalizedFollowee)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User to unfollow not found"));

        if (follower.getFollowing().contains(followee.getId())) {
            follower.getFollowing().remove(followee.getId());
            followee.setFollowers(Math.max(0, followee.getFollowers() - 1));
            userRepository.save(follower);
            userRepository.save(followee);
        }

        return UserResponse.from(followee);
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
