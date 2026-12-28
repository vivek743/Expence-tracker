package vbs.com.expensetracker.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.dto.RegisterRequest;
import vbs.com.expensetracker.dto.UserResponse;
import vbs.com.expensetracker.entity.AppUser;
import vbs.com.expensetracker.exception.DuplicateResourceException;
import vbs.com.expensetracker.repository.AppUserRepository;

@Service
public class AppUserService {
    private final AppUserRepository users;
    private final PasswordEncoder passwords;

    public AppUserService(AppUserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (users.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already registered.");
        }
        // BCrypt has a 72-byte input limit: character-count validation alone cannot cover Unicode.
        // Do not trim or lowercase passwords; those characters are part of the secret.
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes.");
        }
        AppUser user = new AppUser(request.name().trim(), email, passwords.encode(request.password()));
        // Flush here so concurrent duplicate registrations reach the shared 409 handler.
        return UserResponse.from(users.saveAndFlush(user));
    }

    @Transactional(readOnly = true)
    public UserResponse currentUser(String email) {
        return users.findByEmail(email).map(UserResponse::from)
                .orElseThrow(() -> new BadCredentialsException("Authentication is no longer valid."));
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
