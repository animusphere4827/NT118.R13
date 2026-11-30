package com.example.nt118_project.feature.auth.data.dto;

/** POST /auth/login. */
public class LoginRequest {
    public final String email;
    public final String password;

    public LoginRequest(String email, String password) {
        this.email = email;
        this.password = password;
    }
}
