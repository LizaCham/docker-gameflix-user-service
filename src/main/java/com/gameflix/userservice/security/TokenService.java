package com.gameflix.userservice.security;

import com.gameflix.userservice.config.JwtProperties;
import com.gameflix.userservice.user.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TokenService{

    private final JwtEncoder encoder;
    private final JwtProperties props;

    public TokenService(JwtEncoder encoder, JwtProperties props){
        this.encoder = encoder;
        this.props = props;
    }

    public record IssuedToken(String value, long expiresInSeconds){
    }

    public IssuedToken issue(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(props.ttl());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())                    // iss
                .audience(List.of(props.audience()))       // aud
                .subject(String.valueOf(user.getId()))     // sub = user_id
                .issuedAt(now)                             // iat
                .expiresAt(expiresAt)                      // exp
                .id(UUID.randomUUID().toString())          // jti
                .claim("scope", "user")        // -> authority SCOPE_user
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, props.ttl().toSeconds());
    }
}
