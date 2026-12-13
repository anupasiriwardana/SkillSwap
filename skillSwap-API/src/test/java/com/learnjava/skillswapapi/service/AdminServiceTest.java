package com.learnjava.skillswapapi.service;

import com.learnjava.skillswapapi.entity.Skill;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.exception.BadRequestException;
import com.learnjava.skillswapapi.exception.NotFoundException;
import com.learnjava.skillswapapi.repository.ExchangeRequestRepository;
import com.learnjava.skillswapapi.repository.SkillRepository;
import com.learnjava.skillswapapi.repository.UserRepository;
import com.learnjava.skillswapapi.repository.UserSkillRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.learnjava.skillswapapi.support.TestData.skill;
import static com.learnjava.skillswapapi.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock UserRepository userRepository;
    @Mock SkillRepository skillRepository;
    @Mock UserSkillRepository userSkillRepository;
    @Mock ExchangeRequestRepository requestRepository;

    @InjectMocks AdminService adminService;

    private final Skill guitar = skill(1L, "Guitar");

    @Test
    void mergeMovesEverythingToTheTargetBeforeDeletingTheSource() {
        when(skillRepository.findById(1L)).thenReturn(Optional.of(guitar));
        when(skillRepository.existsById(2L)).thenReturn(true);

        adminService.mergeSkill(2L, 1L); // fold skill 2 ("Guitar lessons") into skill 1 ("Guitar")

        // The order matters: duplicates must go first or the reassignment hits the unique index,
        // and the source can only be deleted once nothing points at it any more
        InOrder order = inOrder(userSkillRepository, requestRepository, skillRepository);
        order.verify(userSkillRepository).deleteDuplicatesForMerge(2L, 1L);
        order.verify(userSkillRepository).reassignSkill(2L, guitar);
        order.verify(requestRepository).reassignRequestedSkill(2L, guitar);
        order.verify(requestRepository).reassignOfferedSkill(2L, guitar);
        order.verify(skillRepository).deleteById(2L);
    }

    @Test
    void mergeIntoItselfIsRejectedBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> adminService.mergeSkill(1L, 1L)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(skillRepository, userSkillRepository, requestRepository);
    }

    @Test
    void mergeWithAMissingSourceChangesNothing() {
        when(skillRepository.findById(1L)).thenReturn(Optional.of(guitar));
        when(skillRepository.existsById(2L)).thenReturn(false);

        assertThatThrownBy(() -> adminService.mergeSkill(2L, 1L)).isInstanceOf(NotFoundException.class);
        verify(userSkillRepository, never()).reassignSkill(anyLong(), any());
        verify(skillRepository, never()).deleteById(anyLong());
    }

    @Test
    void adminCanDeactivateAMember() {
        User ben = user(2L, "Ben");
        when(userRepository.findById(2L)).thenReturn(Optional.of(ben));

        assertThat(adminService.setActive(99L, 2L, false).active()).isFalse();
        assertThat(ben.isActive()).isFalse();
    }

    @Test
    void adminCannotDeactivateThemselves() {
        assertThatThrownBy(() -> adminService.setActive(99L, 99L, false)).isInstanceOf(BadRequestException.class);
        verifyNoInteractions(userRepository);
    }
}
