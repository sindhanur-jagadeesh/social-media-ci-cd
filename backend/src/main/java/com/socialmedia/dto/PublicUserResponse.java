package com.socialmedia.dto;

import com.socialmedia.model.User;

import java.time.LocalDateTime;
import java.util.List;

public record PublicUserResponse(
        Long id,
        String username,
        String displayName,
        String avatar,
        String bio,
        String location,
        String website,
        String profession,
        int followers,
        List<Long> following,
        LocalDateTime joinDate
) {
    public static PublicUserResponse from(User user) {
        return new PublicUserResponse(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getAvatar(),
                user.getBio(),
                user.getLocation(),
                user.getWebsite(),
                user.getProfession(),
                user.getFollowers(),
                user.getFollowing() != null ? List.copyOf(user.getFollowing()) : List.of(),
                user.getJoinDate()
        );
    }
}
