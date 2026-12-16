package SkillSpike.dto;

import SkillSpike.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {
    private UserDtos() {}

    public record UserResponse(Long id, String username, String email, User.Role role, Instant createdAt) {
        public static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getUsername(), u.getEmail(), u.getRole(), u.getCreatedAt());
        }
    }

    /** Admin-only: create a user with a chosen role. */
    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 30) @Pattern(regexp = "^[A-Za-z0-9_.-]+$") String username,
            @NotBlank @Email @Size(max = 120) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            User.Role role) {}

    /** All fields optional; only non-null fields are changed. */
    public record UpdateUserRequest(
            @Size(min = 3, max = 30) @Pattern(regexp = "^[A-Za-z0-9_.-]+$") String username,
            @Email @Size(max = 120) String email,
            @Size(min = 8, max = 72) String password) {}

    public record RoleUpdateRequest(@NotNull User.Role role) {}
}
