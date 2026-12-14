package com.learnjava.skillswapapi.integration;

import com.learnjava.skillswapapi.entity.ExchangeRequest;
import com.learnjava.skillswapapi.entity.LearningMode;
import com.learnjava.skillswapapi.entity.ProficiencyLevel;
import com.learnjava.skillswapapi.entity.Profile;
import com.learnjava.skillswapapi.entity.RequestStatus;
import com.learnjava.skillswapapi.entity.Role;
import com.learnjava.skillswapapi.entity.Skill;
import com.learnjava.skillswapapi.entity.SkillType;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.entity.UserSkill;
import com.learnjava.skillswapapi.repository.ExchangeRequestRepository;
import com.learnjava.skillswapapi.repository.ProfileRepository;
import com.learnjava.skillswapapi.repository.SkillRepository;
import com.learnjava.skillswapapi.repository.UserSkillRepository;
import com.learnjava.skillswapapi.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Rules that live in the database schema (V1__init_schema.sql) and in hand-written queries.
 * Unit tests mock the repositories, so these are the only tests that run this SQL.
 *
 * <p>{@code @Transactional} runs each test in one transaction that is rolled back at the end,
 * so the entities saved in a test stay attached to the same persistence context.
 */
@Transactional
class DatabaseRulesIT extends IntegrationTest {

    @Autowired
    private ExchangeRequestRepository requests;
    @Autowired
    private ProfileRepository profiles;
    @Autowired
    private SkillRepository skills;
    @Autowired
    private UserSkillRepository listings;


    @Test
    void theDatabaseAllowsOnlyOnePendingRequestPerPairInEitherDirection() {
        User ann = saveUser("Ann", Role.USER, true);
        User ben = saveUser("Ben", Role.USER, true);
        requests.saveAndFlush(request(ann, ben, RequestStatus.PENDING));

        // the partial unique index uq_requests_pending_pair uses LEAST/GREATEST, so direction doesn't matter
        assertThatThrownBy(() -> requests.saveAndFlush(request(ben, ann, RequestStatus.PENDING)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void finishedRequestsDoNotBlockANewOne() {
        User ann = saveUser("Ann", Role.USER, true);
        User ben = saveUser("Ben", Role.USER, true);
        requests.saveAndFlush(request(ann, ben, RequestStatus.DECLINED));

        requests.saveAndFlush(request(ann, ben, RequestStatus.PENDING)); // "WHERE status = 'PENDING'" in the index

        assertThat(requests.count()).isEqualTo(2);
    }

    @Test
    void nobodyCanSendARequestToThemselves() {
        User ann = saveUser("Ann", Role.USER, true);

        assertThatThrownBy(() -> requests.saveAndFlush(request(ann, ann, RequestStatus.PENDING)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_request_not_self");
    }

    @Test
    void skillNamesAreUniqueAfterNormalising() {
        skills.saveAndFlush(skill("Guitar"));

        assertThatThrownBy(() -> skills.saveAndFlush(skill(" GUITAR ")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---- Hand-written queries ------------------------------------------------------------

    @Test
    void theDirectoryShowsOnlyActiveMembersWithAProfileAndNeverYou() {
        User viewer = saveUser("Viewer", Role.USER, true);
        saveProfile(viewer, "Kandy");
        saveProfile(saveUser("Ann", Role.USER, true), "Kandy");
        saveProfile(saveUser("Gone", Role.USER, false), "Kandy");   // deactivated
        saveProfile(saveUser("Boss", Role.ADMIN, true), "Kandy");   // admin
        saveUser("Shy", Role.USER, true);                          // no profile

        var page = profiles.searchDirectory(viewer.getId(), Role.USER, "", "", PageRequest.of(0, 10));

        assertThat(page.getContent()).extracting(p -> p.getUser().getFirstName()).containsExactly("Ann");
    }

    @Test
    void theDirectoryFiltersByCityAndSkillIgnoringCase() {
        User viewer = saveUser("Viewer", Role.USER, true);
        User ann = saveUser("Ann", Role.USER, true);
        User ben = saveUser("Ben", Role.USER, true);
        saveProfile(ann, "Kandy");
        saveProfile(ben, "Colombo");
        Skill guitar = skills.save(skill("Guitar"));
        listings.save(listing(ann, guitar));
        listings.save(listing(ben, guitar));

        var inKandy = profiles.searchDirectory(viewer.getId(), Role.USER, "%kan%", "%guit%", PageRequest.of(0, 10));

        assertThat(inKandy.getContent()).extracting(p -> p.getUser().getFirstName()).containsExactly("Ann");
    }

    @Test
    void skillSuggestionsListTheMostUsedSkillFirst() {
        User ann = saveUser("Ann", Role.USER, true);
        User ben = saveUser("Ben", Role.USER, true);
        Skill pianoBasics = skills.save(skill("Piano basics"));
        Skill piano = skills.save(skill("Piano"));
        listings.save(listing(ann, piano));
        listings.save(listing(ben, piano));
        listings.save(listing(ann, pianoBasics));

        var suggestions = skills.suggest("%pia%", PageRequest.of(0, 5));

        assertThat(suggestions).extracting(Skill::getName).containsExactly("Piano", "Piano basics");
    }

    // ---- Builders (no ids: the database assigns them) -------------------------------------

    private User saveUser(String firstName, Role role, boolean active) {
        return userRepository.save(User.builder()
                .email(firstName.toLowerCase() + "@example.com")
                .passwordHash("not-used")
                .firstName(firstName)
                .lastName("Test")
                .role(role)
                .active(active)
                .build());
    }

    private void saveProfile(User user, String city) {
        profiles.save(Profile.builder().user(user).city(city).country("Sri Lanka")
                .phone("0771234567").about("Hello").build());
    }

    private static Skill skill(String name) {
        return Skill.builder().name(Skill.tidy(name)).normalizedName(Skill.normalize(name)).build();
    }

    private static UserSkill listing(User user, Skill skill) {
        return UserSkill.builder().user(user).skill(skill).type(SkillType.TEACH)
                .level(ProficiencyLevel.INTERMEDIATE).mode(LearningMode.ONLINE).build();
    }

    private static ExchangeRequest request(User sender, User recipient, RequestStatus status) {
        return ExchangeRequest.builder().sender(sender).recipient(recipient).status(status).build();
    }
}
