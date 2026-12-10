package com.gameflix.userservice.auth;

import com.gameflix.userservice.user.UserProfileResponse;

//Module 3 design says that login "returns a JWT along with basic profile information".

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresIn,      // seconds until the token's exp claim (1800 seconds or 30 mins)
        UserProfileResponse user
){
}
