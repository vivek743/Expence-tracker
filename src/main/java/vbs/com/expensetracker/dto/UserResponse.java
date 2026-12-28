package vbs.com.expensetracker.dto;

import java.time.Instant;
import vbs.com.expensetracker.entity.AppUser;

// Explicit allow-list of public fields prevents passwords and hashes leaking through JSON.
public record UserResponse(Long id, String name, String email, Instant createdAt) {
    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getCreatedAt());
    }
}
