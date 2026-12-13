package com.learnjava.skillswapapi.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SkillTest {

    @Test
    void tidyTrimsAndCollapsesInnerSpaces() {
        assertThat(Skill.tidy("  Classical    Guitar ")).isEqualTo("Classical Guitar");
    }

    @Test
    void normalizeIgnoresCaseAndSpacingSoDuplicatesAreCaught() {
        // These must map to the same value, or the unique index on normalized_name would let duplicates in
        assertThat(Skill.normalize("Guitar")).isEqualTo(Skill.normalize("  guitar "));
        assertThat(Skill.normalize("Web   Design")).isEqualTo("web design");
    }
}
