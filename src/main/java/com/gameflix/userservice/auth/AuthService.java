package com.gameflix.userservice.auth;

import com.gameflix.userservice.error.EmailAlreadyRegisteredException;
import com.gameflix.userservice.error.InvalidCredentialsException;
import com.gameflix.userservice.security.TokenService;
import com.gameflix.userservice.user.User;
import com.gameflix.userservice.user.UserProfileResponse;
import com.gameflix.userservice.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService){
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public UserProfileResponse register(RegisterRequest request){
        String email = normalize(request.email());
        String hash = passwordEncoder.encode(request.password()); // hashed BEFORE it touches the database

        User saved;
        try{
            // No "does this email exist?" pre-check: two concurrent registrations
            // could both pass it. The unique constraint decides, and we translate
            // its violation into a 409.
            saved = users.saveAndFlush(new User(email, hash, request.displayName().trim()));
        } catch (DataIntegrityViolationException e){
            if (isEmailConstraintViolation(e)){
                throw new EmailAlreadyRegisteredException();
            }
            throw e;
        }
        return UserProfileResponse.from(saved);
    }

    public LoginResponse login(LoginRequest request){
        if (request == null || isBlank(request.email()) || isBlank(request.password())){
            throw new InvalidCredentialsException();
        }

        Optional<User> user = users.findByEmail(normalize(request.email()));
        String hashToCheck = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hashToCheck);

        if (user.isEmpty() || !matches){
            throw new InvalidCredentialsException(); // same exception and message either way
        }

        User u = user.get();
        TokenService.IssuedToken token = tokenService.issue(u);
        return new LoginResponse(token.value(), "Bearer", token.expiresInSeconds(), UserProfileResponse.from(u));
    }

    private static boolean isEmailConstraintViolation(DataIntegrityViolationException e){
        Throwable t = e;
        while (t != null){
            String msg = t.getMessage();
            if (msg != null && msg.contains(User.EMAIL_UNIQUE_CONSTRAINT)){
                return true;
            }
            t = t.getCause();
        }
        return false;
    }

    private static String normalize(String email){
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String s){
        return s == null || s.isBlank();
    }
}
