package com.gameflix.userservice.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid email address")
        @Size(max = 255, message = "email must be at most 255 characters")
        String email,

        // bcrypt only reads the first 72 BYTES of input; a 64-character cap keeps
        // even multi-byte passwords safely under that limit.
        @NotBlank(message = "password is required")
        @Size(min = 8, max = 64, message = "password must be between 8 and 64 characters")
        String password,

        @NotBlank(message = "displayName is required")
        @Size(max = 100, message = "displayName must be at most 100 characters")
        String displayName
) {
    // Records auto-generate toString() with every field, which would put the plaintext password into any log line that prints this object.
    @Override
    public String toString(){
        return "RegisterRequest{email='" + email + "', password=[REDACTED], displayName='" + displayName + "'}";
    }
}
