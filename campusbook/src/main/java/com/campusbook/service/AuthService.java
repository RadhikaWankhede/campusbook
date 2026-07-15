package com.campusbook.service;

import com.campusbook.dto.AuthDtos.*;
import com.campusbook.exception.ApiException;
import com.campusbook.model.Role;
import com.campusbook.model.User;
import com.campusbook.repository.UserRepository;
import com.campusbook.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        if (userRepository.existsByUsername(req.username())) {
            throw ApiException.badRequest("That username is taken");
        }
        if (userRepository.existsByEmail(req.email())) {
            throw ApiException.badRequest("That email is already registered");
        }

        User user = new User(
                req.username(),
                passwordEncoder.encode(req.password()),
                req.fullName(),
                req.email(),
                req.role(),
                req.department());

        if (req.role() == Role.STUDENT) {
            if (req.mentorId() == null) {
                throw ApiException.badRequest("A student needs a mentor - pass mentorId");
            }
            User mentor = userRepository.findById(req.mentorId())
                    .orElseThrow(() -> ApiException.notFound("Mentor"));
            if (mentor.getRole() != Role.MENTOR) {
                throw ApiException.badRequest(mentor.getFullName() + " is not a mentor");
            }
            user.setMentor(mentor);
        }

        User saved = userRepository.save(user);
        return TokenResponse.of(jwtService.generateToken(saved), jwtService.getExpirySeconds(), saved);
    }

    public TokenResponse login(LoginRequest req) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(req.username(), req.password()));
        } catch (BadCredentialsException e) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED,
                    "Username or password is incorrect");
        }
        User user = userRepository.findByUsername(req.username())
                .orElseThrow(() -> ApiException.notFound("Account"));
        return TokenResponse.of(jwtService.generateToken(user), jwtService.getExpirySeconds(), user);
    }

    /** The User entity behind the current token. */
    public User currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "Sign in to continue");
        }
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> ApiException.notFound("Account"));
    }

    public List<User> mentors() {
        return userRepository.findByRole(Role.MENTOR);
    }

    public List<User> allUsers() {
        return userRepository.findAll();
    }
}
