package com.learnjava.skillswapapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.learnjava.skillswapapi.dto.auth.AuthResponse;
import com.learnjava.skillswapapi.dto.auth.CurrentUserResponse;
import com.learnjava.skillswapapi.dto.match.MatchesResponse;
import com.learnjava.skillswapapi.dto.request.CreateExchangeRequest;
import com.learnjava.skillswapapi.dto.request.ExchangeRequestResponse;
import com.learnjava.skillswapapi.dto.skill.UserSkillResponse;
import com.learnjava.skillswapapi.entity.RequestStatus;
import com.learnjava.skillswapapi.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static com.learnjava.skillswapapi.entity.SkillType.LEARN;
import static com.learnjava.skillswapapi.entity.SkillType.TEACH;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The main story of the app, end to end through the API: two members list skills, find each
 * other as a match, send and accept a swap request, and only then see each other's contact details.
 */
class SkillSwapJourneyIT extends IntegrationTest {

    @Test
    void twoMembersFindEachOtherAndSwapSkills() {
        AuthResponse ann = member("Ann", "Colombo");
        AuthResponse ben = member("Ben", "Kandy");

        // Different spellings of a skill end up as one skill row
        UserSkillResponse benTeachesGuitar = listSkill(ben.token(), "Guitar", TEACH);
        UserSkillResponse annLearnsGuitar = listSkill(ann.token(), "  guitar ", LEARN);
        assertThat(annLearnsGuitar.skillId()).isEqualTo(benTeachesGuitar.skillId());

        listSkill(ben.token(), "Spanish", LEARN);
        UserSkillResponse annTeachesSpanish = listSkill(ann.token(), "Spanish", TEACH);

        // Ann sees Ben as a mutual match: he teaches what she wants, and wants what she teaches
        MatchesResponse matches = get("/api/matches", ann.token(), MatchesResponse.class).getBody();
        assertThat(matches.mutual()).extracting(m -> m.firstName()).containsExactly("Ben");

        // Ann asks Ben for guitar lessons, offering Spanish
        CreateExchangeRequest ask = new CreateExchangeRequest(ben.user().id(), benTeachesGuitar.skillId(),
                annTeachesSpanish.skillId(), "Hi Ben!");
        ResponseEntity<ExchangeRequestResponse> sent = post("/api/requests", ann.token(), ask, ExchangeRequestResponse.class);
        assertThat(sent.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(sent.getBody().status()).isEqualTo(RequestStatus.PENDING);
        assertThat(sent.getBody().contact()).as("no contact details before acceptance").isNull();

        // Ben sees it waiting for him
        assertThat(get("/api/auth/me", ben.token(), CurrentUserResponse.class).getBody().pendingIncomingRequests())
                .isEqualTo(1);
        ExchangeRequestResponse[] incoming = get("/api/requests/incoming", ben.token(), ExchangeRequestResponse[].class).getBody();
        assertThat(incoming).hasSize(1);
        assertThat(incoming[0].sender().firstName()).isEqualTo("Ann");
        assertThat(incoming[0].contact()).isNull();

        // Ben accepts and now sees Ann's contact details
        Long requestId = sent.getBody().id();
        ExchangeRequestResponse accepted =
                post("/api/requests/" + requestId + "/accept", ben.token(), null, ExchangeRequestResponse.class).getBody();
        assertThat(accepted.status()).isEqualTo(RequestStatus.ACCEPTED);
        assertThat(accepted.respondedAt()).isNotNull();
        assertThat(accepted.contact().email()).isEqualTo("ann@example.com");

        // ... and Ann sees Ben's
        ExchangeRequestResponse[] outgoing = get("/api/requests/outgoing", ann.token(), ExchangeRequestResponse[].class).getBody();
        assertThat(outgoing[0].contact().email()).isEqualTo("ben@example.com");
        assertThat(outgoing[0].contact().phone()).isEqualTo("077 123 4567");
    }

    @Test
    void onlyOnePendingRequestBetweenTwoMembers() {
        AuthResponse ann = member("Ann", "Colombo");
        AuthResponse ben = member("Ben", "Kandy");
        Long annGuitar = listSkill(ann.token(), "Guitar", TEACH).skillId();
        Long benPiano = listSkill(ben.token(), "Piano", TEACH).skillId();
        post("/api/requests", ann.token(), new CreateExchangeRequest(ben.user().id(), benPiano, null, null), JsonNode.class);

        // Ben asking Ann back counts as the same pair
        ResponseEntity<JsonNode> reverse = post("/api/requests", ben.token(),
                new CreateExchangeRequest(ann.user().id(), annGuitar, null, null), JsonNode.class);

        assertThat(reverse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(jdbc.queryForObject("select count(*) from exchange_requests", Integer.class)).isEqualTo(1);
    }

    @Test
    void aRequestCanBeAnsweredOnlyOnce() {
        AuthResponse ann = member("Ann", "Colombo");
        AuthResponse ben = member("Ben", "Kandy");
        Long benPiano = listSkill(ben.token(), "Piano", TEACH).skillId();
        Long id = post("/api/requests", ann.token(), new CreateExchangeRequest(ben.user().id(), benPiano, null, null),
                ExchangeRequestResponse.class).getBody().id();
        post("/api/requests/" + id + "/decline", ben.token(), null, JsonNode.class);

        ResponseEntity<JsonNode> acceptLater = post("/api/requests/" + id + "/accept", ben.token(), null, JsonNode.class);

        assertThat(acceptLater.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(acceptLater.getBody().path("detail").asText()).isEqualTo("This request has already been declined.");
    }

    @Test
    void membersWithoutAProfileCannotSendRequests() {
        AuthResponse ann = register("Ann"); // signed up, but no profile yet
        AuthResponse ben = member("Ben", "Kandy");
        Long benPiano = listSkill(ben.token(), "Piano", TEACH).skillId();

        ResponseEntity<JsonNode> response = post("/api/requests", ann.token(),
                new CreateExchangeRequest(ben.user().id(), benPiano, null, null), JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().path("detail").asText()).isEqualTo("Complete your profile before sending requests.");
    }
}
