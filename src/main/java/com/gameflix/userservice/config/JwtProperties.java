package com.gameflix.userservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "gameflix.jwt")
public record JwtProperties(
        String secret,     // Base64-encoded HMAC key, >= 32 bytes
        String issuer,     // "iss" claim we set and require
        String audience,   // "aud" claim we set and require
        Duration ttl       // token lifetime -> "exp" claim
) {
}
