package vbs.com.expensetracker.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import vbs.com.expensetracker.dto.UserResponse;
import vbs.com.expensetracker.service.AppUserService;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final AppUserService users;

    public UserController(AppUserService users) { this.users = users; }

    // Resolve the user from the authenticated principal, never a caller-supplied user ID.
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(Authentication authentication) {
        return ResponseEntity.ok(users.currentUser(authentication.getName()));
    }
}
