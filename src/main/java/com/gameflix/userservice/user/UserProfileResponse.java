package com.gameflix.userservice.user;

import java.time.LocalDateTime;

/**
 * What the API returns about a user. Built field-by-field from the entity,
 * so the password hash can never leak into a response by accident.
 */
public record UserProfileResponse(
        Long id,
        String email,
        String displayName,
        String subscriptionTier,
        LocalDateTime createdAt
){
    public static UserProfileResponse from(User user){
        return new UserProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getDisplayName(),
                user.getSubscriptionTier(),
                user.getCreatedAt()
        );
    }
}
