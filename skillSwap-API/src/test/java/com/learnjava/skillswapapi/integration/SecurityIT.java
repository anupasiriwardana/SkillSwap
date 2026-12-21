package com.learnjava.skillswapapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.learnjava.skillswapapi.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

/** The security rules from SecurityConfig, checked through the real filter chain. */
class SecurityIT extends IntegrationTest {

    @Test
    void healthCheckIsPublicAndSeesTheDatabase() {
        ResponseEntity<JsonNode> response = get("/actuator/health", null, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("status").asText()).isEqualTo("UP");
    }

    @Test
    void theRunningVersionIsPublic() {
        ResponseEntity<JsonNode> response = get("/api/version", null, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("commit").asText()).isNotBlank();
    }

    @Test
    void protectedEndpointsNeedAToken() {
        ResponseEntity<JsonNode> response = get("/api/me/skills", null, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path("detail").asText()).isEqualTo("Please sign in to continue.");
    }

    @Test
    void aForgedTokenIsTreatedAsNoToken() {
        String token = register("Ann").token();
        String forged = token.substring(0, token.length() - 4) + "AAAA"; // signature no longer matches

        assertThat(get("/api/me/skills", forged, JsonNode.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void membersCannotReachTheAdminArea() {
        String token = register("Ann").token();

        ResponseEntity<JsonNode> response = get("/api/admin/stats", token, JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody().path("detail").asText()).isEqualTo("You do not have access to this resource.");
    }

    @Test
    void adminsCanReachTheAdminArea() {
        register("Ann");

        ResponseEntity<JsonNode> response = get("/api/admin/stats", adminToken(), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().path("members").asLong()).isEqualTo(1);
    }
}
