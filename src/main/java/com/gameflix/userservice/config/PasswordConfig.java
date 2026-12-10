package com.gameflix.userservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

@Configuration
public class PasswordConfig{

    @Bean
    public PasswordEncoder passwordEncoder(@Value("${gameflix.security.bcrypt-strength:12}") int strength){
        if (strength < 10){
            throw new IllegalStateException("bcrypt strength must be >= 10 (OWASP minimum)");
        }
        String idForEncode = "bcrypt";
        Map<String, PasswordEncoder> encoders = Map.of(idForEncode, new BCryptPasswordEncoder(strength));
        return new DelegatingPasswordEncoder(idForEncode, encoders);
    }
}
