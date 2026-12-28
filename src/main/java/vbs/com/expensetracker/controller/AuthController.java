package vbs.com.expensetracker.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import vbs.com.expensetracker.dto.LoginRequest;
import vbs.com.expensetracker.dto.RegisterRequest;
import vbs.com.expensetracker.dto.UserResponse;
import vbs.com.expensetracker.service.AppUserService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AppUserService users;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionStrategy;
    private final SecurityContextRepository contexts;

    public AuthController(AppUserService users, AuthenticationManager authenticationManager,
                          SessionAuthenticationStrategy sessionStrategy, SecurityContextRepository contexts) {
        this.users = users;
        this.authenticationManager = authenticationManager;
        this.sessionStrategy = sessionStrategy;
        this.contexts = contexts;
    }

    // Registration creates an account; it does not automatically log the browser in.
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(201).body(users.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest credentials,
                                             HttpServletRequest request, HttpServletResponse response) {
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(
                        AppUserService.normalizeEmail(credentials.email()), credentials.password()));
        UserResponse user = users.currentUser(authentication.getName());
        sessionStrategy.onAuthentication(authentication, request, response);
        // Setting the thread-local context alone would authenticate only this request.
        // Explicitly save it to the session so the JSESSIONID cookie works on later requests.
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return ResponseEntity.ok(user);
    }

    // The frontend calls this at startup and after login/logout. Send the returned token
    // in the returned headerName for every POST/PUT/DELETE, including registration and login.
    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getHeaderName(), token.getParameterName(), token.getToken());
    }

    public record CsrfResponse(String headerName, String parameterName, String token) {}
}
