package vbs.com.expensetracker.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.List;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.dto.RegisterRequest;
import vbs.com.expensetracker.dto.UserResponse;
import vbs.com.expensetracker.entity.AppUser;
import vbs.com.expensetracker.entity.Category;
import vbs.com.expensetracker.entity.SubCategory;
import vbs.com.expensetracker.exception.DuplicateResourceException;
import vbs.com.expensetracker.repository.AppUserRepository;
import vbs.com.expensetracker.repository.CategoryRepository;
import vbs.com.expensetracker.repository.SubCategoryRepository;

@Service
public class AppUserService {
    // Templates are just names, not shared database rows. Each account receives its own copies.
    private static final List<StarterCategory> STARTER_CATEGORIES = List.of(
            new StarterCategory("food", List.of("breakfast", "lunch", "dinner")),
            new StarterCategory("transport", List.of("public transport", "fuel")),
            new StarterCategory("bills", List.of("electricity", "internet")),
            new StarterCategory("shopping", List.of("groceries", "clothing")));

    private final CategoryRepository categories;
    private final SubCategoryRepository subcategories;
    private final AppUserRepository users;
    private final PasswordEncoder passwords;

    public AppUserService(AppUserRepository users, PasswordEncoder passwords,
                          CategoryRepository categories, SubCategoryRepository subcategories) {
        this.categories = categories;
        this.subcategories = subcategories;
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
        AppUser savedUser = users.saveAndFlush(user);
        // Join the registration transaction: a failure creating defaults rolls back the account too.
        // Registration is anonymous, so use the new account directly rather than CurrentUserService.
        createStarterCategories(savedUser);
        return UserResponse.from(savedUser);
    }

    private void createStarterCategories(AppUser user) {
        for (StarterCategory starter : STARTER_CATEGORIES) {
            Category category = categories.save(new Category(starter.name(), user));
            for (String name : starter.subcategories()) {
                subcategories.save(new SubCategory(name, category));
            }
        }
    }

    // No special flag or protected seed rows: users can rename/remove these like ordinary categories.
    // Run only during successful registration, never on login or startup, so deleted defaults stay deleted.
    private record StarterCategory(String name, List<String> subcategories) {}

    @Transactional(readOnly = true)
    public UserResponse currentUser(String email) {
        return users.findByEmail(email).map(UserResponse::from)
                .orElseThrow(() -> new BadCredentialsException("Authentication is no longer valid."));
    }

    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
