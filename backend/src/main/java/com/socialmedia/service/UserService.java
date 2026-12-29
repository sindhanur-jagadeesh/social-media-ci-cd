package com.socialmedia.service;

import com.socialmedia.dto.PublicUserResponse;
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
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<PublicUserResponse> getAllUsers() {
        return userRepository.findAllActiveUsers().stream()
                .map(PublicUserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PublicUserResponse getUserById(String id) {
        Long parsedId;
        try {
            parsedId = Long.valueOf(id);
        } catch (NumberFormatException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid user ID format");
        }

        User user = userRepository.findById(parsedId)
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return PublicUserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public PublicUserResponse getUserByEmail(String email) {
        User user = userRepository.findByEmail(normalizeEmail(email))
                .filter(User::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        return PublicUserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public List<PublicUserResponse> searchUsers(String query) {
        if (query == null || query.trim().isEmpty()) {
            return List.of();
        }
        return userRepository.searchUsers(query.trim()).stream()
                .map(PublicUserResponse::from)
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
    public PublicUserResponse followUser(String followerEmail, String followeeIdentifier) {
        Long followerId = userRepository.findIdByEmailIgnoreCase(normalizeEmail(followerEmail))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));
        Long followeeId = resolveIdByIdentifier(followeeIdentifier)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User to follow not found"));

        if (followerId.equals(followeeId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Users cannot follow themselves");
        }

        // Acquire pessimistic write locks in deterministic ascending ID order BEFORE loading entities
        // so Hibernate reads fresh state and never deadlocks on mutual follows.
        User[] locked = lockUsersInOrder(followerId, followeeId);
        User follower = locked[0];
        User followee = locked[1];

        if (!followee.isActive()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "User to follow not found");
        }

        if (!follower.getFollowing().contains(followee.getId())) {
            follower.getFollowing().add(followee.getId());
            userRepository.saveAndFlush(follower);
        }

        int actualFollowers = Math.toIntExact(userRepository.countFollowers(followee.getId()));
        if (followee.getFollowers() != actualFollowers) {
            followee.setFollowers(actualFollowers);
            followee = userRepository.saveAndFlush(followee);
        }

        return PublicUserResponse.from(followee);
    }

    @Transactional
    public PublicUserResponse unfollowUser(String followerEmail, String followeeIdentifier) {
        Long followerId = userRepository.findIdByEmailIgnoreCase(normalizeEmail(followerEmail))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));
        Long followeeId = resolveIdByIdentifier(followeeIdentifier)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User to unfollow not found"));

        if (followerId.equals(followeeId)) {
            User self = userRepository.findById(followerId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Current user not found"));
            return PublicUserResponse.from(self);
        }

        User[] locked = lockUsersInOrder(followerId, followeeId);
        User follower = locked[0];
        User followee = locked[1];

        Long targetId = followee.getId();
        if (follower.getFollowing().removeIf(id -> id.equals(targetId))) {
            userRepository.saveAndFlush(follower);
        }

        int actualFollowers = Math.toIntExact(userRepository.countFollowers(followee.getId()));
        if (followee.getFollowers() != actualFollowers) {
            followee.setFollowers(actualFollowers);
            followee = userRepository.saveAndFlush(followee);
        }

        return PublicUserResponse.from(followee);
    }

    private User[] lockUsersInOrder(Long followerId, Long followeeId) {
        Long firstId = Math.min(followerId, followeeId);
        Long secondId = Math.max(followerId, followeeId);

        User first = userRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        User second = userRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));

        return followerId.equals(firstId) ? new User[]{first, second} : new User[]{second, first};
    }

    Optional<Long> resolveIdByIdentifier(String identifier) {
        if (identifier == null || identifier.trim().isEmpty()) {
            return Optional.empty();
        }
        String trimmed = identifier.trim();
        if (trimmed.contains("@")) {
            return userRepository.findIdByEmailIgnoreCase(trimmed);
        }
        Optional<Long> byUsername = userRepository.findIdByUsernameIgnoreCase(trimmed);
        if (byUsername.isPresent()) {
            return byUsername;
        }
        try {
            Long parsedId = Long.valueOf(trimmed);
            return userRepository.existsById(parsedId) ? Optional.of(parsedId) : Optional.empty();
        } catch (NumberFormatException ignored) {
            return Optional.empty();
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
