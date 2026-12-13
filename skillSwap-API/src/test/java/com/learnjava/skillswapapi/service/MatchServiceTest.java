package com.learnjava.skillswapapi.service;

import com.learnjava.skillswapapi.dto.match.MatchesResponse;
import com.learnjava.skillswapapi.entity.LearningMode;
import com.learnjava.skillswapapi.entity.Role;
import com.learnjava.skillswapapi.entity.Skill;
import com.learnjava.skillswapapi.entity.SkillType;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.repository.ProfileRepository;
import com.learnjava.skillswapapi.repository.UserSkillRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static com.learnjava.skillswapapi.support.TestData.listing;
import static com.learnjava.skillswapapi.support.TestData.profile;
import static com.learnjava.skillswapapi.support.TestData.skill;
import static com.learnjava.skillswapapi.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MatchServiceTest {

    @Mock UserSkillRepository userSkills;
    @Mock ProfileRepository profiles;
    @Mock ConnectionService connections;
    @InjectMocks MatchService matchService;

    private final Skill guitar = skill(1L, "Guitar");
    private final Skill maths = skill(2L, "Mathematics");
    private final Skill spanish = skill(3L, "Spanish");

    private final User ann = user(10L, "Ann");   // the viewer
    private final User ben = user(20L, "Ben");   // a mutual match
    private final User cara = user(30L, "Cara"); // can teach Ann, wants nothing from her

    @BeforeEach
    void annTeachesGuitarAndWantsMathsAndSpanish() {
        when(userSkills.findAllByUserId(10L)).thenReturn(List.of(
                listing(ann, guitar, SkillType.TEACH, LearningMode.ONLINE),
                listing(ann, maths, SkillType.LEARN, LearningMode.ONLINE),
                listing(ann, spanish, SkillType.LEARN, LearningMode.ONLINE)));
        // Ben teaches maths and wants guitar; Cara teaches Spanish, in person only
        when(userSkills.findListingsOfOthers(eq(SkillType.TEACH), anyCollection(), eq(10L), eq(Role.USER)))
                .thenReturn(List.of(
                        listing(ben, maths, SkillType.TEACH, LearningMode.BOTH),
                        listing(cara, spanish, SkillType.TEACH, LearningMode.IN_PERSON)));
        when(userSkills.findListingsOfOthers(eq(SkillType.LEARN), anyCollection(), eq(10L), eq(Role.USER)))
                .thenReturn(List.of(listing(ben, guitar, SkillType.LEARN, LearningMode.ONLINE)));
        when(profiles.findByUserIdIn(anyCollection()))
                .thenReturn(List.of(profile(ben, "Colombo"), profile(cara, "Kandy")));
        when(connections.connectionsWith(anyLong(), anyCollection())).thenReturn(Map.of());
    }

    @Test
    void groupsMembersIntoMutualAndOneWayMatches() {
        MatchesResponse result = matchService.findMatches(10L, null, null);

        assertThat(result.mutual()).extracting("firstName").containsExactly("Ben");
        assertThat(result.canTeachYou()).extracting("firstName").containsExactly("Cara");
        assertThat(result.wantToLearn()).isEmpty();
    }

    @Test
    void onlineFilterDropsInPersonOnlyListings() {
        MatchesResponse online = matchService.findMatches(10L, LearningMode.ONLINE, null);

        assertThat(online.mutual()).extracting("firstName").containsExactly("Ben"); // BOTH always qualifies
        assertThat(online.canTeachYou()).isEmpty();
    }

    @Test
    void cityFilterIsCaseInsensitiveAndMatchesPartOfTheName() {
        MatchesResponse inKandy = matchService.findMatches(10L, null, " kan ");

        assertThat(inKandy.mutual()).isEmpty();
        assertThat(inKandy.canTeachYou()).extracting("firstName").containsExactly("Cara");
    }

    @Test
    void membersWithoutAProfileAreHidden() {
        when(profiles.findByUserIdIn(anyCollection())).thenReturn(List.of(profile(cara, "Kandy")));

        MatchesResponse result = matchService.findMatches(10L, null, null);

        assertThat(result.mutual()).isEmpty();
        assertThat(result.canTeachYou()).extracting("firstName").containsExactly("Cara");
    }

    @Test
    void aNewMemberWithNoSkillsGetsNoMatchesAndNoSearch() {
        when(userSkills.findAllByUserId(10L)).thenReturn(List.of());

        MatchesResponse result = matchService.findMatches(10L, null, null);

        assertThat(result.mutual()).isEmpty();
        assertThat(result.hasTeachSkills()).isFalse();
        assertThat(result.hasLearnSkills()).isFalse();
        verifyNoInteractions(profiles);
    }
}
