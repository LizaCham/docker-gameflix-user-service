package com.gameflix.userservice.error;

/**
 * Thrown for EVERY login failure (unknown email, wrong password, missing field).
 * One message for all causes, so the response can't be used to discover which
 * emails are registered.
 */
public class InvalidCredentialsException extends RuntimeException {
    public static final String MESSAGE = "Invalid email or password";

    public InvalidCredentialsException() {
        super(MESSAGE);
    }
}
