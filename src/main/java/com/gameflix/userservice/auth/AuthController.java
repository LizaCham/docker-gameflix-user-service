package com.gameflix.userservice.auth;

import com.gameflix.userservice.user.UserProfileResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    //201 created400 invalid input
    //409 email already registered

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfileResponse register(@Valid @RequestBody RegisterRequest request){
        return authService.register(request);
    }

    //200 with token
    //401 on any credential failure
    
    @PostMapping("/login")
    public LoginResponse login(@RequestBody(required = false) LoginRequest request){
        return authService.login(request);
    }
}
