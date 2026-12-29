package com.socialmedia.dto;

import com.socialmedia.model.User;

import java.time.LocalDateTime;
import java.util.List;

public record UserResponse(
        Long id,
        String username,
        String displayName,
        String email,
        String avatar,
        String bio,
        String location,
        String website,
        String birthDate,
        String profession,
        int followers,
        List<Long> following,
        LocalDateTime joinDate,
        LocalDateTime lastModified,
        boolean active
) {
    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getEmail(),
                user.getAvatar(),
                user.getBio(),
                user.getLocation(),
                user.getWebsite(),
                user.getBirthDate(),
                user.getProfession(),
                user.getFollowers(),
                user.getFollowing() != null ? List.copyOf(user.getFollowing()) : List.of(),
                user.getJoinDate(),
                user.getLastModified(),
                user.isActive()
        );
    }
}
