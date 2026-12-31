package vbs.com.expensetracker;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import vbs.com.expensetracker.repository.AppUserRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Keep real security filters active. No mock user: test the actual JSON login and session persistence.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthenticationTests {
    private static final String PASSWORD = "Learning-Java-123!";
    @Autowired private MockMvc mvc;
    @Autowired private AppUserRepository users;
    @Autowired private PasswordEncoder passwords;

    @Test
    void registrationHashesPasswordAndDoesNotLogIn() throws Exception {
        var result = register("Learner@Example.com");
        result.andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Learner"))
                .andExpect(jsonPath("$.email").value("learner@example.com"))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        var user = users.findByEmail("learner@example.com").orElseThrow();
        assertNotEquals(PASSWORD, user.getPasswordHash());
        assertTrue(user.getPasswordHash().startsWith("{bcrypt}"));
        assertTrue(passwords.matches(PASSWORD, user.getPasswordHash()));
        assertNotNull(user.getCreatedAt());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void emailUniquenessIsCaseInsensitive() throws Exception {
        register("learner@example.com").andExpect(status().isCreated());
        register("LEARNER@EXAMPLE.COM").andExpect(status().isConflict());
        assertEquals(1, users.count());
    }

    @Test
    void loginPersistsAuthenticationAndMeNeverLeaksCredentials() throws Exception {
        register("learner@example.com");
        MockHttpSession session = login();
        mvc.perform(get("/api/users/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("learner@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(get("/api/expenses").session(session)).andExpect(status().isOk());
        SecurityContext context = (SecurityContext) session.getAttribute("SPRING_SECURITY_CONTEXT");
        // The session principal does not retain the password hash after authentication.
        assertNull(((UserDetails) context.getAuthentication().getPrincipal()).getPassword());
    }

    @ParameterizedTest
    @ValueSource(strings = {"learner@example.com", "unknown@example.com"})
    void incorrectCredentialsUseTheSameUnauthorizedMessage(String email) throws Exception {
        register("learner@example.com");
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email, "Wrong-password-123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/register", "/api/auth/login", "/api/auth/logout"})
    void missingCsrfIsForbiddenEvenOnPublicAuthEndpoints(String endpoint) throws Exception {
        mvc.perform(post(endpoint).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void anonymousRequestsCannotReadExpensesOrCurrentUser() throws Exception {
        mvc.perform(get("/api/expenses")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void validationRejectsWeakPasswordsAndInvalidEmails() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \",\"email\":\"invalid\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
        assertEquals(0, users.count());
    }

    @Test
    void unicodePasswordCannotBypassBcryptByteLimit() throws Exception {
        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Learner\",\"email\":\"learner@example.com\",\"password\":\""
                                + "界".repeat(30) + "\"}"))
                .andExpect(status().isBadRequest());
        assertEquals(0, users.count());
    }

    @Test
    void authenticatedWritesStillRequireCsrf() throws Exception {
        register("learner@example.com");
        MockHttpSession session = login();
        mvc.perform(post("/api/categories").session(session).param("name", "Custom category"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/categories").session(session).with(csrf()).param("name", "Custom category"))
                .andExpect(status().isCreated());
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        register("learner@example.com");
        MockHttpSession session = login();
        mvc.perform(post("/api/auth/logout").session(session).with(csrf()))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void realBrowserTokenFlowRotatesSessionAndCsrfToken() throws Exception {
        // Obtain a genuine token/session rather than using the csrf() test shortcut.
        MvcResult bootstrap = mvc.perform(get("/api/auth/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) bootstrap.getRequest().getSession(false);
        String originalSessionId = session.getId();
        String token = JsonPath.read(bootstrap.getResponse().getContentAsString(), "$.token");
        String header = JsonPath.read(bootstrap.getResponse().getContentAsString(), "$.headerName");
        mvc.perform(post("/api/auth/register").session(session).header(header, token)
                        .contentType(MediaType.APPLICATION_JSON).content(registerJson("learner@example.com")))
                .andExpect(status().isCreated());
        // Simulate a valid incoming session cookie; attaching a MockHttpSession alone
        // does not mark the requested session ID as valid in MockMvc.
        mvc.perform(post("/api/auth/login").session(session).header(header, token)
                        .with(request -> {
                            request.setRequestedSessionId(session.getId());
                            request.setRequestedSessionIdValid(true);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON).content(loginJson("learner@example.com", PASSWORD)))
                .andExpect(status().isOk());
        assertNotEquals(originalSessionId, session.getId());
        mvc.perform(get("/api/users/me").session(session)).andExpect(status().isOk());
        // The pre-login token is no longer accepted after authentication.
        mvc.perform(post("/api/auth/logout").session(session).header(header, token))
                .andExpect(status().isForbidden());
        MvcResult refreshed = mvc.perform(get("/api/auth/csrf").session(session)).andReturn();
        String newToken = JsonPath.read(refreshed.getResponse().getContentAsString(), "$.token");
        mvc.perform(post("/api/auth/logout").session(session).header(header, newToken))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());
    }

    private org.springframework.test.web.servlet.ResultActions register(String email) throws Exception {
        return mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(registerJson(email)));
    }

    private MockHttpSession login() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson("LEARNER@EXAMPLE.COM", PASSWORD)))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private String registerJson(String email) {
        return "{\"name\":\"Learner\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
    }

    private String loginJson(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}
