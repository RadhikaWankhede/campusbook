package com.campusbook.controller;

import com.campusbook.dto.AuthDtos.*;
import com.campusbook.model.User;
import com.campusbook.security.JwtService;
import com.campusbook.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Registration, login, and identity. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    /** 1. POST /api/auth/register - create an account, get a token back. Public. */
    @PostMapping("/register")
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    /** 2. POST /api/auth/login - exchange credentials for a token. Public. */
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest req) {
        return ResponseEntity.ok(authService.login(req));
    }

    /** 3. GET /api/auth/me - who the current token belongs to. Any signed-in role. */
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(UserResponse.from(authService.currentUser()));
    }

    /** 4. GET /api/auth/mentors - mentor list, used by the sign-up form. */
    @GetMapping("/mentors")
    public ResponseEntity<List<UserResponse>> mentors() {
        return ResponseEntity.ok(authService.mentors().stream().map(UserResponse::from).toList());
    }

    /** 5. GET /api/auth/users - full directory. ADMIN only. */
    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserResponse>> users() {
        return ResponseEntity.ok(authService.allUsers().stream().map(UserResponse::from).toList());
    }

    /** 6. POST /api/auth/refresh - issue a fresh token for the current session. */
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh() {
        User user = authService.currentUser();
        return ResponseEntity.ok(TokenResponse.of(
                jwtService.generateToken(user), jwtService.getExpirySeconds(), user));
    }

    /** 7. POST /api/auth/logout - tokens are stateless, so the client just drops it. */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout() {
        return ResponseEntity.ok(Map.of("message", "Signed out. Discard the token on your side."));
    }
}
