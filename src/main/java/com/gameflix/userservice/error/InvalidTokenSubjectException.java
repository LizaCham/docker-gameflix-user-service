package com.gameflix.userservice.error;

/** Token was validly signed but its subject doesn't map to an existing user. */
public class InvalidTokenSubjectException extends RuntimeException {
    public InvalidTokenSubjectException() {
        super("Missing, invalid, or expired token");
    }
}
