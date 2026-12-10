package com.gameflix.userservice.auth;

public record LoginRequest(String email, String password){

    @Override
    public String toString(){
        return "LoginRequest{email='" + email + "', password=[REDACTED]}";
    }
}
