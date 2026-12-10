package com.gameflix.userservice.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

@Configuration
public class JwtConfig{

    private static final int MIN_KEY_BYTES = 32; // 256 bits: required minimum for HS256

    @Bean
    public SecretKey jwtSigningKey(JwtProperties props){
        if (props.secret() == null || props.secret().isBlank()){
            throw new IllegalStateException(
                    "No JWT secret configured. Set gameflix.jwt.secret in application-local.properties "
                            + "or the GAMEFLIX_JWT_SECRET environment variable (openssl rand -base64 32).");
        }
        byte[] keyBytes;
        try{
            keyBytes = Base64.getDecoder().decode(props.secret().trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("gameflix.jwt.secret must be Base64-encoded", e);
        }
        if (keyBytes.length < MIN_KEY_BYTES){
            // OWASP: weak HMAC secrets can be brute-forced offline from a single captured token.
            throw new IllegalStateException("gameflix.jwt.secret must decode to at least 32 bytes (256 bits)");
        }
        return new SecretKeySpec(keyBytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey){
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSigningKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey, JwtProperties props){
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                // Pin the algorithm: tokens claiming "none" or any other alg are rejected
                // (OWASP: algorithm confusion).
                .macAlgorithm(MacAlgorithm.HS256)
                .build();

        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                // exp / nbf timestamp checks + iss must match exactly
                JwtValidators.createDefaultWithIssuer(props.issuer()),
                // aud must contain our audience
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        aud -> aud != null && aud.contains(props.audience())),
                // exp must be PRESENT (the timestamp validator alone accepts a token with no exp)
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull)
        );
        decoder.setJwtValidator(validator);
        return decoder;
    }
}
