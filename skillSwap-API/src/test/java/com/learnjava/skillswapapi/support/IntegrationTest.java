package com.learnjava.skillswapapi.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.learnjava.skillswapapi.dto.auth.AuthResponse;
import com.learnjava.skillswapapi.dto.auth.LoginRequest;
import com.learnjava.skillswapapi.dto.auth.RegisterRequest;
import com.learnjava.skillswapapi.dto.profile.ProfileRequest;
import com.learnjava.skillswapapi.dto.skill.UserSkillRequest;
import com.learnjava.skillswapapi.dto.skill.UserSkillResponse;
import com.learnjava.skillswapapi.entity.LearningMode;
import com.learnjava.skillswapapi.entity.ProficiencyLevel;
import com.learnjava.skillswapapi.entity.Role;
import com.learnjava.skillswapapi.entity.SkillType;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base class for integration tests: the whole application runs on a random port, talks to a
 * real PostgreSQL (see {@link PostgresContainerConfig}), and tests call it over real HTTP.
 *
 * <p>The properties below replace the values the app normally reads from .env, so the tests
 * never touch a real database or depend on anyone's local secrets.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.jwt.secret=aW50ZWdyYXRpb24tdGVzdC1zZWNyZXQtdGhhdC1pcy1sb25nLWVub3VnaA==",
                "app.admin.email=",
                "app.admin.password=",
                "app.cors.allowed-origins="
        })
@Import(PostgresContainerConfig.class)
public abstract class IntegrationTest {

    protected static final String PASSWORD = "correct-horse-1";

    @Autowired
    protected TestRestTemplate http;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Every test starts from empty tables, so tests can't affect each other. */
    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("TRUNCATE exchange_requests, user_skills, profiles, skills, users RESTART IDENTITY CASCADE");
    }

    // ---- Calling the API ------------------------------------------------------------------

    protected <T> ResponseEntity<T> get(String path, String token, Class<T> type) {
        return call(HttpMethod.GET, path, token, null, type);
    }

    protected <T> ResponseEntity<T> post(String path, String token, Object body, Class<T> type) {
        return call(HttpMethod.POST, path, token, body, type);
    }

    protected <T> ResponseEntity<T> put(String path, String token, Object body, Class<T> type) {
        return call(HttpMethod.PUT, path, token, body, type);
    }

    protected <T> ResponseEntity<T> patch(String path, String token, Object body, Class<T> type) {
        return call(HttpMethod.PATCH, path, token, body, type);
    }

    protected <T> ResponseEntity<T> call(HttpMethod method, String path, String token, Object body, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return http.exchange(path, method, new HttpEntity<>(body, headers), type);
    }

    // ---- Setting up members ---------------------------------------------------------------

    /** Signs up through the API and returns the session (token + user). */
    protected AuthResponse register(String firstName) {
        RegisterRequest request = new RegisterRequest(firstName, "Test",
                firstName.toLowerCase() + "@example.com", PASSWORD);
        ResponseEntity<AuthResponse> response = post("/api/auth/register", null, request, AuthResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    /** Signs up and saves a complete profile, so the member can use the whole app. */
    protected AuthResponse member(String firstName, String city) {
        AuthResponse session = register(firstName);
        ProfileRequest profile = new ProfileRequest(firstName, "Test", null, "Hi, I'm " + firstName + ".",
                "077 123 4567", "Sri Lanka", city, null);
        assertThat(put("/api/me/profile", session.token(), profile, JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        return session;
    }

    /** Lists a skill to teach or learn, online, and returns the listing. */
    protected UserSkillResponse listSkill(String token, String skillName, SkillType type) {
        UserSkillRequest request = new UserSkillRequest(skillName, type, ProficiencyLevel.INTERMEDIATE,
                LearningMode.ONLINE, null, null, null);
        ResponseEntity<UserSkillResponse> response = post("/api/me/skills", token, request, UserSkillResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    /** Admins can't sign up through the API, so insert one directly and log in. */
    protected String adminToken() {
        userRepository.save(User.builder()
                .email("admin@example.com")
                .passwordHash(passwordEncoder.encode(PASSWORD))
                .firstName("Admin")
                .lastName("User")
                .role(Role.ADMIN)
                .active(true)
                .build());
        return login("admin@example.com", PASSWORD).getBody().token();
    }

    protected ResponseEntity<AuthResponse> login(String email, String password) {
        return post("/api/auth/login", null, new LoginRequest(email, password), AuthResponse.class);
    }
}
