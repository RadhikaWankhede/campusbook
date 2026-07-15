package com.campusbook.dto;

import com.campusbook.model.Role;
import com.campusbook.model.User;
import jakarta.validation.constraints.*;

/** Request/response shapes for AuthController. */
public class AuthDtos {

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password) {
    }

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 60) String username,
            @NotBlank @Size(min = 6, max = 100) String password,
            @NotBlank String fullName,
            @NotBlank @Email String email,
            @NotNull Role role,
            String department,
            Long mentorId) {
    }

    public record TokenResponse(
            String token,
            String tokenType,
            long expiresInSeconds,
            UserResponse user) {

        public static TokenResponse of(String token, long expiresInSeconds, User user) {
            return new TokenResponse(token, "Bearer", expiresInSeconds, UserResponse.from(user));
        }
    }

    public record UserResponse(
            Long id,
            String username,
            String fullName,
            String email,
            Role role,
            String department,
            String mentorName) {

        public static UserResponse from(User u) {
            return new UserResponse(
                    u.getId(), u.getUsername(), u.getFullName(), u.getEmail(),
                    u.getRole(), u.getDepartment(),
                    u.getMentor() == null ? null : u.getMentor().getFullName());
        }
    }
}
