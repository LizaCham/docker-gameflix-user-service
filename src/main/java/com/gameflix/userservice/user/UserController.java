package com.gameflix.userservice.user;

import com.gameflix.userservice.error.InvalidTokenSubjectException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserRepository users;

    public UserController(UserRepository users){
        this.users = users;
    }

    //GET /api/users/me (protected).

    @GetMapping("/me")
    public UserProfileResponse me(@AuthenticationPrincipal Jwt jwt){
        Long userId;
        try{
            userId = Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException | NullPointerException e){
            throw new InvalidTokenSubjectException();
        }
        return users.findById(userId)
                .map(UserProfileResponse::from)
                // Valid signature but the account no longer exists -> treat the token as unusable.
                .orElseThrow(InvalidTokenSubjectException::new);
    }
}
