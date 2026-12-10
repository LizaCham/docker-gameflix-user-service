package com.gameflix.userservice;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameflix.userservice.config.JwtProperties;
import com.gameflix.userservice.user.User;
import com.gameflix.userservice.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the real application (real security chain, real MySQL "gameflix_test" database)
 * and calls it through MockMvc. Covers the six required cases plus extra failure paths.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    private static final String EMAIL = "test.player@gameflix.dev";
    private static final String PASSWORD = "Throwaway-Pass-123";
    private static final String DISPLAY_NAME = "TestPlayer";

    /** A fresh random signing key per test run, so no JWT secret is committed anywhere. */
    @DynamicPropertySource
    static void randomJwtSecret(DynamicPropertyRegistry registry) {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        registry.add("gameflix.jwt.secret", () -> Base64.getEncoder().encodeToString(key));
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired JwtEncoder jwtEncoder;
    @Autowired JwtProperties jwtProps;

    @BeforeEach
    void cleanDatabase() {
        users.deleteAll();
    }

    // ---------------------------------------------------------------- helpers

    private String registerBody(String email, String password, String displayName) throws Exception {
        return json.writeValueAsString(new java.util.LinkedHashMap<String, String>() {{
            put("email", email);
            put("password", password);
            put("displayName", displayName);
        }});
    }

    private String loginBody(String email, String password) throws Exception {
        return json.writeValueAsString(new java.util.LinkedHashMap<String, String>() {{
            put("email", email);
            put("password", password);
        }});
    }

    private void registerDefaultUser() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(EMAIL, PASSWORD, DISPLAY_NAME)))
                .andExpect(status().isCreated());
    }

    private String loginAndGetToken() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private static JsonNode decodePayload(String token) throws Exception {
        String payload = token.split("\\.")[1];
        byte[] bytes = Base64.getUrlDecoder().decode(payload);
        return new ObjectMapper().readTree(new String(bytes, StandardCharsets.UTF_8));
    }

    private String mintToken(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    // ================================================================ REGISTER

    @Nested
    @DisplayName("POST /api/auth/register")
    class Register {

        @Test
        @DisplayName("[Required 1] valid registration -> 201, profile returned, no password or hash in response")
        void registerSuccess() throws Exception {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody(EMAIL, PASSWORD, DISPLAY_NAME)))
                    .andDo(print())
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.email").value(EMAIL))
                    .andExpect(jsonPath("$.displayName").value(DISPLAY_NAME))
                    .andExpect(jsonPath("$.subscriptionTier").value("FREE"))
                    .andExpect(jsonPath("$.password").doesNotExist())
                    .andExpect(jsonPath("$.passwordHash").doesNotExist())
                    .andExpect(content().string(not(containsString(PASSWORD))))
                    .andExpect(content().string(not(containsString("$2a$"))));
        }

        @Test
        @DisplayName("stored password is a {bcrypt} hash at strength 12, never the plaintext")
        void storedValueIsHash() throws Exception {
            registerDefaultUser();
            User saved = users.findByEmail(EMAIL).orElseThrow();
            assertThat(saved.getPasswordHash())
                    .isNotEqualTo(PASSWORD)
                    .doesNotContain(PASSWORD)
                    .startsWith("{bcrypt}$2a$12$")
                    .hasSize(68);
        }

        @Test
        @DisplayName("[Required 2] duplicate email -> 409")
        void duplicateEmail() throws Exception {
            registerDefaultUser();
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody(EMAIL, "Another-Pass-456", "SomeoneElse")))
                    .andDo(print())
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409));
        }

        @Test
        @DisplayName("duplicate email with different capitalization -> 409")
        void duplicateEmailDifferentCase() throws Exception {
            registerDefaultUser();
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("Test.Player@GameFlix.dev", "Another-Pass-456", "SomeoneElse")))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("invalid input (bad email, short password, blank name) -> 400 with field errors")
        void invalidInput() throws Exception {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody("not-an-email", "short", "")))
                    .andDo(print())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.email").exists())
                    .andExpect(jsonPath("$.fieldErrors.password").exists())
                    .andExpect(jsonPath("$.fieldErrors.displayName").exists());
        }

        @Test
        @DisplayName("password over 64 characters -> 400 (bcrypt 72-byte limit)")
        void passwordTooLong() throws Exception {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content(registerBody(EMAIL, "a".repeat(65), DISPLAY_NAME)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fieldErrors.password").exists());
        }

        @Test
        @DisplayName("malformed JSON -> 400")
        void malformedJson() throws Exception {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content("{not json"))
                    .andExpect(status().isBadRequest());
        }
    }

    // ================================================================ LOGIN

    @Nested
    @DisplayName("POST /api/auth/login")
    class Login {

        @Test
        @DisplayName("[Required 3] correct credentials -> 200 with signed JWT carrying exp, iss, aud, sub")
        void loginSuccess() throws Exception {
            registerDefaultUser();
            MvcResult result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody(EMAIL, PASSWORD)))
                    .andDo(print())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").isString())
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(1800))
                    .andExpect(jsonPath("$.user.email").value(EMAIL))
                    .andReturn();

            String token = json.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
            assertThat(token.split("\\.")).hasSize(3); // header.payload.signature

            JsonNode payload = decodePayload(token);
            Long userId = users.findByEmail(EMAIL).orElseThrow().getId();
            assertThat(payload.get("sub").asText()).isEqualTo(String.valueOf(userId));
            assertThat(payload.get("iss").asText()).isEqualTo("gameflix-user-service");
            assertThat(payload.get("aud").toString()).contains("gameflix-api");
            assertThat(payload.get("exp").asLong() - payload.get("iat").asLong()).isEqualTo(1800);
            // nothing confidential in the readable payload
            assertThat(payload.toString()).doesNotContain(PASSWORD).doesNotContain(EMAIL).doesNotContain("bcrypt");
        }

        @Test
        @DisplayName("[Required 4] wrong password -> 401 with generic message")
        void wrongPassword() throws Exception {
            registerDefaultUser();
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody(EMAIL, "Wrong-Password-999")))
                    .andDo(print())
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"))
                    .andExpect(jsonPath("$.accessToken").doesNotExist());
        }

        @Test
        @DisplayName("unknown email -> 401 with the SAME generic message as a wrong password")
        void unknownEmail() throws Exception {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("nobody@gameflix.dev", PASSWORD)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }

        @Test
        @DisplayName("missing password -> 401 (still just a credential failure)")
        void missingPassword() throws Exception {
            registerDefaultUser();
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + EMAIL + "\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }
    }

    // ================================================================ ME

    @Nested
    @DisplayName("GET /api/users/me")
    class Me {

        @Test
        @DisplayName("[Required 5] valid token -> 200 with the caller's own profile")
        void validToken() throws Exception {
            registerDefaultUser();
            String token = loginAndGetToken();
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andDo(print())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(EMAIL))
                    .andExpect(jsonPath("$.displayName").value(DISPLAY_NAME))
                    .andExpect(jsonPath("$.passwordHash").doesNotExist());
        }

        @Test
        @DisplayName("[Required 6a] missing token -> 401")
        void missingToken() throws Exception {
            mvc.perform(get("/api/users/me"))
                    .andDo(print())
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        }

        @Test
        @DisplayName("[Required 6b] tampered token (payload edited, signature kept) -> 401")
        void tamperedPayload() throws Exception {
            registerDefaultUser();
            String token = loginAndGetToken();
            String[] parts = token.split("\\.");
            // Attacker edits the readable payload to claim to be user 999999...
            String forgedPayload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
                    .replaceFirst("\"sub\":\"\\d+\"", "\"sub\":\"999999\"");
            String forgedToken = parts[0] + "."
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(forgedPayload.getBytes(StandardCharsets.UTF_8))
                    + "." + parts[2];
            // ...but can't re-sign it without the secret, so the signature check fails.
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + forgedToken))
                    .andDo(print())
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("tampered signature -> 401")
        void tamperedSignature() throws Exception {
            registerDefaultUser();
            String token = loginAndGetToken();
            char last = token.charAt(token.length() - 1);
            String broken = token.substring(0, token.length() - 1) + (last == 'A' ? 'B' : 'A');
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + broken))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("expired token -> 401")
        void expiredToken() throws Exception {
            registerDefaultUser();
            Long id = users.findByEmail(EMAIL).orElseThrow().getId();
            Instant past = Instant.now().minus(2, ChronoUnit.HOURS);
            String expired = mintToken(JwtClaimsSet.builder()
                    .issuer(jwtProps.issuer()).audience(List.of(jwtProps.audience()))
                    .subject(String.valueOf(id)).claim("scope", "user")
                    .issuedAt(past).expiresAt(past.plus(30, ChronoUnit.MINUTES))
                    .build());
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("token with wrong audience -> 401")
        void wrongAudience() throws Exception {
            registerDefaultUser();
            Long id = users.findByEmail(EMAIL).orElseThrow().getId();
            Instant now = Instant.now();
            String token = mintToken(JwtClaimsSet.builder()
                    .issuer(jwtProps.issuer()).audience(List.of("some-other-api"))
                    .subject(String.valueOf(id)).claim("scope", "user")
                    .issuedAt(now).expiresAt(now.plus(30, ChronoUnit.MINUTES))
                    .build());
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("token with no exp claim -> 401")
        void missingExp() throws Exception {
            registerDefaultUser();
            Long id = users.findByEmail(EMAIL).orElseThrow().getId();
            String token = mintToken(JwtClaimsSet.builder()
                    .issuer(jwtProps.issuer()).audience(List.of(jwtProps.audience()))
                    .subject(String.valueOf(id)).claim("scope", "user")
                    .issuedAt(Instant.now())
                    .build());
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("unsigned alg:none token -> 401")
        void algNone() throws Exception {
            registerDefaultUser();
            Long id = users.findByEmail(EMAIL).orElseThrow().getId();
            long now = Instant.now().getEpochSecond();
            Base64.Encoder b64 = Base64.getUrlEncoder().withoutPadding();
            String header = b64.encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
            String payload = b64.encodeToString(("{\"sub\":\"" + id + "\",\"iss\":\"" + jwtProps.issuer()
                    + "\",\"aud\":[\"" + jwtProps.audience() + "\"],\"scope\":\"user\",\"iat\":" + now
                    + ",\"exp\":" + (now + 1800) + "}").getBytes(StandardCharsets.UTF_8));
            mvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + header + "." + payload + "."))
                    .andExpect(status().isUnauthorized());
        }
    }

    // ================================================================ CORS

    @Nested
    @DisplayName("CORS")
    class Cors {

        @Test
        @DisplayName("preflight from the configured front-end origin is allowed")
        void allowedOrigin() throws Exception {
            mvc.perform(options("/api/auth/login")
                            .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
        }

        @Test
        @DisplayName("preflight from any other origin is rejected")
        void otherOrigin() throws Exception {
            mvc.perform(options("/api/auth/login")
                            .header(HttpHeaders.ORIGIN, "https://evil.example")
                            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                    .andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        }
    }
}
