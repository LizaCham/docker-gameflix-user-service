package com.gameflix.userservice.auth;

import com.gameflix.userservice.error.EmailAlreadyRegisteredException;
import com.gameflix.userservice.error.InvalidCredentialsException;
import com.gameflix.userservice.user.User;
import com.gameflix.userservice.user.UserProfileResponse;
import com.gameflix.userservice.user.UserRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Service-layer tests for AuthService (GameFlix's version of the MovieService
 * example). These call the service directly instead of going through HTTP,
 * using the same "test" profile and gameflix_test database as the
 * integration tests.
 */
@SpringBootTest
@ActiveProfiles("test")
class AuthServiceTest {

    private static final String PASSWORD = "Throwaway-Pass-123";

    /** Random signing key per run, same as AuthFlowIntegrationTest, so no secret is committed. */
    @DynamicPropertySource
    static void randomJwtSecret(DynamicPropertyRegistry registry) {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        registry.add("gameflix.jwt.secret", () -> Base64.getEncoder().encodeToString(key));
    }

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository users;

    @BeforeEach
    void cleanDatabase() {
        users.deleteAll();
    }

    // Required test: mirrors getAllMovies_ShouldReturnList from the handout.
    @Test
    @DisplayName("register saves the new user, so the user list is not empty")
    void register_ShouldAddUserToList() {
        authService.register(new RegisterRequest("player.one@gameflix.dev", PASSWORD, "PlayerOne"));

        var allUsers = users.findAll();
        Assertions.assertFalse(allUsers.isEmpty());
        Assertions.assertEquals(1, allUsers.size());
    }

    // Additional test 1: real logic in register().
    @Test
    @DisplayName("register normalizes the email and never stores the plain password")
    void register_ShouldNormalizeEmailAndHashPassword() {
        UserProfileResponse profile = authService.register(
                new RegisterRequest("  Mixed.Case@GameFlix.DEV  ", PASSWORD, "  CasePlayer  "));

        // Email is trimmed and lowercased, display name is trimmed
        Assertions.assertEquals("mixed.case@gameflix.dev", profile.email());
        Assertions.assertEquals("CasePlayer", profile.displayName());
        Assertions.assertEquals(User.DEFAULT_TIER, profile.subscriptionTier());

        // The database holds a bcrypt hash, not the password itself
        User saved = users.findByEmail("mixed.case@gameflix.dev").orElseThrow();
        Assertions.assertNotEquals(PASSWORD, saved.getPasswordHash());
        Assertions.assertTrue(saved.getPasswordHash().startsWith("{bcrypt}"));
    }

    // Additional test 2: duplicate emails are rejected, even with different casing.
    @Test
    @DisplayName("register rejects an email that is already taken")
    void register_DuplicateEmail_ShouldThrow() {
        authService.register(new RegisterRequest("taken@gameflix.dev", PASSWORD, "FirstPlayer"));

        Assertions.assertThrows(EmailAlreadyRegisteredException.class, () ->
                authService.register(new RegisterRequest("TAKEN@gameflix.dev", PASSWORD, "SecondPlayer")));
        Assertions.assertEquals(1, users.count());
    }

    // Additional test 3: login gives the same generic error for every kind of failure.
    @Test
    @DisplayName("login fails the same way for a wrong password and an unknown email")
    void login_BadCredentials_ShouldThrowGenericError() {
        authService.register(new RegisterRequest("real.player@gameflix.dev", PASSWORD, "RealPlayer"));

        InvalidCredentialsException wrongPassword = Assertions.assertThrows(InvalidCredentialsException.class, () ->
                authService.login(new LoginRequest("real.player@gameflix.dev", "Wrong-Pass-999")));
        InvalidCredentialsException unknownEmail = Assertions.assertThrows(InvalidCredentialsException.class, () ->
                authService.login(new LoginRequest("nobody@gameflix.dev", PASSWORD)));

        // Same message either way, so attackers can't tell which emails exist
        Assertions.assertEquals(wrongPassword.getMessage(), unknownEmail.getMessage());

        // And the correct password still works, returning a Bearer token
        LoginResponse ok = authService.login(new LoginRequest("real.player@gameflix.dev", PASSWORD));
        Assertions.assertFalse(ok.accessToken().isBlank());
    }
}
