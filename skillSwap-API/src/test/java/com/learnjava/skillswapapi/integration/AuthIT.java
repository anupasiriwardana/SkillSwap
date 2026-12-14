package com.learnjava.skillswapapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.learnjava.skillswapapi.dto.auth.AuthResponse;
import com.learnjava.skillswapapi.dto.auth.CurrentUserResponse;
import com.learnjava.skillswapapi.dto.auth.RegisterRequest;
import com.learnjava.skillswapapi.entity.Role;
import com.learnjava.skillswapapi.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Sign-up, login and "who am I", from HTTP request to database row and back. */
class AuthIT extends IntegrationTest {

    @Test
    void signUpReturnsATokenThatWorksOnTheNextRequest() {
        RegisterRequest request = new RegisterRequest("Ann", "Perera", "Ann@Example.COM", PASSWORD);

        ResponseEntity<AuthResponse> signUp = post("/api/auth/register", null, request, AuthResponse.class);
        assertThat(signUp.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<CurrentUserResponse> me =
                get("/api/auth/me", signUp.getBody().token(), CurrentUserResponse.class);

        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().email()).isEqualTo("ann@example.com");
        assertThat(me.getBody().role()).isEqualTo(Role.USER);
        assertThat(me.getBody().profileCompleted()).isFalse();
    }

    @Test
    void thePasswordIsStoredAsABcryptHash() {
        register("Ann");

        String stored = jdbc.queryForObject("select password_hash from users where email = 'ann@example.com'", String.class);

        assertThat(stored).isNotEqualTo(PASSWORD).startsWith("$2a$");
    }

    @Test
    void anEmailCanOnlyBeUsedOnce() {
        register("Ann");
        RegisterRequest again = new RegisterRequest("Other", "Ann", "ANN@example.com", PASSWORD);

        ResponseEntity<JsonNode> response = post("/api/auth/register", null, again, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(jdbc.queryForObject("select count(*) from users", Integer.class)).isEqualTo(1);
    }

    @Test
    void invalidSignUpsListEveryBadField() {
        Map<String, String> body = Map.of("firstName", "Ann", "lastName", "Test", "email", "not-an-email", "password", "short");

        ResponseEntity<JsonNode> response = post("/api/auth/register", null, body, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        JsonNode errors = response.getBody().path("errors");
        assertThat(errors.path("email").asText()).isEqualTo("Enter a valid email");
        assertThat(errors.path("password").asText()).isEqualTo("Password must be 8 to 72 characters");
    }

    @Test
    void loginIgnoresTheCaseOfTheEmail() {
        register("Ann");

        ResponseEntity<AuthResponse> response = login("ANN@Example.COM", PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().token()).isNotBlank();
    }

    @Test
    void aWrongPasswordIsRefused() {
        register("Ann");

        ResponseEntity<JsonNode> response = post("/api/auth/login", null,
                Map.of("email", "ann@example.com", "password", "wrong-password"), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("detail").asText()).isEqualTo("Incorrect email or password.");
    }

    @Test
    void aDeactivatedMemberIsLockedOutStraightAway() {
        AuthResponse ann = register("Ann");
        String admin = adminToken();

        ResponseEntity<JsonNode> deactivate = patch("/api/admin/users/" + ann.user().id() + "/status", admin,
                Map.of("active", false), JsonNode.class);
        assertThat(deactivate.getStatusCode()).isEqualTo(HttpStatus.OK);

        // The token Ann already holds stops working, because every request re-checks the account
        assertThat(get("/api/auth/me", ann.token(), JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        // and she can't get a new one
        ResponseEntity<JsonNode> login = post("/api/auth/login", null,
                Map.of("email", "ann@example.com", "password", PASSWORD), JsonNode.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(login.getBody().path("detail").asText()).isEqualTo("This account has been deactivated.");
    }
}
