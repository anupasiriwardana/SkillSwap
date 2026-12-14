package com.learnjava.skillswapapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.learnjava.skillswapapi.dto.auth.AuthResponse;
import com.learnjava.skillswapapi.dto.request.CreateExchangeRequest;
import com.learnjava.skillswapapi.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static com.learnjava.skillswapapi.entity.SkillType.LEARN;
import static com.learnjava.skillswapapi.entity.SkillType.TEACH;
import static org.assertj.core.api.Assertions.assertThat;


class AdminSkillMergeIT extends IntegrationTest {

    @Test
    void mergingMovesListingsAndRequestsAndDropsDuplicates() {
        AuthResponse ann = member("Ann", "Colombo");
        AuthResponse ben = member("Ben", "Kandy");
        AuthResponse cara = member("Cara", "Galle");

        Long guitar = listSkill(ben.token(), "Guitar", TEACH).skillId();
        Long lessons = listSkill(ben.token(), "Guitar lessons", TEACH).skillId(); // Ben would have Guitar twice
        listSkill(cara.token(), "Guitar lessons", TEACH);                           // Cara's should just move
        listSkill(ann.token(), "Guitar lessons", LEARN);
        post("/api/requests", ann.token(), new CreateExchangeRequest(ben.user().id(), lessons, null, null), JsonNode.class);

        ResponseEntity<JsonNode> merge = post("/api/admin/skills/" + lessons + "/merge", adminToken(),
                Map.of("targetSkillId", guitar), JsonNode.class);
        assertThat(merge.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(count("select count(*) from skills where id = " + lessons)).as("source skill deleted").isZero();
        assertThat(count("select count(*) from user_skills where skill_id = " + guitar + " and type = 'TEACH'"))
                .as("Ben once, Cara moved over").isEqualTo(2);
        assertThat(count("select count(*) from user_skills where skill_id = " + guitar + " and type = 'LEARN'"))
                .as("Ann's wish moved over").isEqualTo(1);
        assertThat(count("select count(*) from exchange_requests where requested_skill_id = " + guitar))
                .as("the request now points at Guitar").isEqualTo(1);
    }

    @Test
    void deletingASkillAlsoDeletesItsListings() {
        AuthResponse ben = member("Ben", "Kandy");
        Long juggling = listSkill(ben.token(), "Juggling", TEACH).skillId();

        ResponseEntity<JsonNode> delete = call(org.springframework.http.HttpMethod.DELETE,
                "/api/admin/skills/" + juggling, adminToken(), null, JsonNode.class);

        assertThat(delete.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(count("select count(*) from user_skills")).as("removed by ON DELETE CASCADE").isZero();
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
