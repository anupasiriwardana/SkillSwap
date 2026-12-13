package com.learnjava.skillswapapi.support;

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


public final class TestData {

    private TestData() {
    }

    public static User user(Long id, String firstName) {
        return User.builder()
                .id(id)
                .email(firstName.toLowerCase() + "@example.com")
                .firstName(firstName)
                .lastName("Test")
                .role(Role.USER)
                .active(true)
                .build();
    }

    public static Skill skill(Long id, String name) {
        return Skill.builder().id(id).name(name).normalizedName(Skill.normalize(name)).build();
    }

    public static Profile profile(User user, String city) {
        return Profile.builder().userId(user.getId()).user(user).city(city).phone("0771234567").build();
    }

    public static UserSkill listing(User user, Skill skill, SkillType type, LearningMode mode) {
        return UserSkill.builder().user(user).skill(skill).type(type)
                .level(ProficiencyLevel.INTERMEDIATE).mode(mode).build();
    }

    public static ExchangeRequest request(Long id, User sender, User recipient, Skill requested, RequestStatus status) {
        return ExchangeRequest.builder()
                .id(id)
                .sender(sender)
                .recipient(recipient)
                .requestedSkill(requested)
                .status(status)
                .build();
    }
}
