package vbs.com.expensetracker.config;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

// Security filters run outside controller advice. Return the same ProblemDetail shape there.
// Fixed messages avoid echoing credentials or internal exception details into the response.
public final class SecurityErrors {
    private SecurityErrors() {}

    public static void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(401);
        response.setContentType("application/problem+json");
        response.getWriter().write("""
                {"type":"about:blank","title":"Unauthorized","status":401,"detail":"Authentication required."}
                """);
    }

    public static void forbidden(HttpServletResponse response) throws IOException {
        response.setStatus(403);
        response.setContentType("application/problem+json");
        response.getWriter().write("""
                {"type":"about:blank","title":"Forbidden","status":403,"detail":"Access denied or invalid CSRF token."}
                """);
    }
}
