package com.learnjava.skillswapapi.service;

import com.learnjava.skillswapapi.dto.request.CreateExchangeRequest;
import com.learnjava.skillswapapi.dto.request.ExchangeRequestResponse;
import com.learnjava.skillswapapi.entity.ExchangeRequest;
import com.learnjava.skillswapapi.entity.RequestStatus;
import com.learnjava.skillswapapi.entity.Role;
import com.learnjava.skillswapapi.entity.Skill;
import com.learnjava.skillswapapi.entity.SkillType;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.exception.BadRequestException;
import com.learnjava.skillswapapi.exception.ConflictException;
import com.learnjava.skillswapapi.exception.NotFoundException;
import com.learnjava.skillswapapi.repository.ExchangeRequestRepository;
import com.learnjava.skillswapapi.repository.ProfileRepository;
import com.learnjava.skillswapapi.repository.SkillRepository;
import com.learnjava.skillswapapi.repository.UserRepository;
import com.learnjava.skillswapapi.repository.UserSkillRepository;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static com.learnjava.skillswapapi.support.TestData.profile;
import static com.learnjava.skillswapapi.support.TestData.request;
import static com.learnjava.skillswapapi.support.TestData.skill;
import static com.learnjava.skillswapapi.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;


@ExtendWith(MockitoExtension.class)
class ExchangeRequestServiceTest {

    @Mock ExchangeRequestRepository requestRepository;
    @Mock UserRepository userRepository;
    @Mock ProfileRepository profileRepository;
    @Mock SkillRepository skillRepository;
    @Mock UserSkillRepository userSkillRepository;

    @InjectMocks ExchangeRequestService service;

    private final User ann = user(1L, "Ann");
    private final User ben = user(2L, "Ben");
    private final Skill guitar = skill(10L, "Guitar");
    private final Skill maths = skill(20L, "Mathematics");

    @Nested
    class Send {

        // Ann asks Ben to teach her guitar, offering maths in return
        private final CreateExchangeRequest annToBen = new CreateExchangeRequest(2L, 10L, 20L, "  Hi Ben!  ");

        @Test
        void savesAPendingRequestWhenEveryRuleIsMet() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));
            when(profileRepository.existsById(1L)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(2L, 10L, SkillType.TEACH)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(1L, 20L, SkillType.TEACH)).thenReturn(true);
            when(requestRepository.existsBetween(1L, 2L, RequestStatus.PENDING)).thenReturn(false);
            when(userRepository.getReferenceById(1L)).thenReturn(ann);
            when(skillRepository.getReferenceById(10L)).thenReturn(guitar);
            when(skillRepository.getReferenceById(20L)).thenReturn(maths);
            when(requestRepository.save(any())).thenAnswer(call -> {
                ExchangeRequest toSave = call.getArgument(0);
                toSave.setId(99L); // the database would assign the id
                return toSave;
            });
            when(requestRepository.findWithDetailsById(99L)).thenAnswer(call -> Optional.of(savedRequest()));

            ExchangeRequestResponse response = service.send(1L, annToBen);

            // Capture what was handed to save() and check it field by field
            ArgumentCaptor<ExchangeRequest> saved = ArgumentCaptor.forClass(ExchangeRequest.class);
            verify(requestRepository).save(saved.capture());
            assertThat(saved.getValue().getStatus()).isEqualTo(RequestStatus.PENDING);
            assertThat(saved.getValue().getMessage()).isEqualTo("Hi Ben!");
            assertThat(saved.getValue().getOfferedSkill()).isSameAs(maths);

            assertThat(response.status()).isEqualTo(RequestStatus.PENDING);
            assertThat(response.contact()).as("contact details stay hidden until accepted").isNull();
        }

        @Test
        void refusesARequestToYourself() {
            CreateExchangeRequest toSelf = new CreateExchangeRequest(1L, 10L, null, null);

            assertThatThrownBy(() -> service.send(1L, toSelf))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("yourself");
            verify(requestRepository, never()).save(any());
        }

        @Test
        void treatsADeactivatedMemberAsNotFound() {
            ben.setActive(false);
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));

            assertThatThrownBy(() -> service.send(1L, annToBen)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void treatsAnAdminAsNotFound() {
            ben.setRole(Role.ADMIN);
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));

            assertThatThrownBy(() -> service.send(1L, annToBen)).isInstanceOf(NotFoundException.class);
        }

        @Test
        void requiresTheSenderToHaveAProfile() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));
            when(profileRepository.existsById(1L)).thenReturn(false);

            assertThatThrownBy(() -> service.send(1L, annToBen))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("profile");
        }

        @Test
        void requiresTheRecipientToTeachTheRequestedSkill() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));
            when(profileRepository.existsById(1L)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(2L, 10L, SkillType.TEACH)).thenReturn(false);

            assertThatThrownBy(() -> service.send(1L, annToBen))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("doesn't teach");
        }

        @Test
        void onlyAllowsOfferingSkillsTheSenderTeaches() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));
            when(profileRepository.existsById(1L)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(2L, 10L, SkillType.TEACH)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(1L, 20L, SkillType.TEACH)).thenReturn(false);

            assertThatThrownBy(() -> service.send(1L, annToBen))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("offer");
        }

        @Test
        void refusesASecondPendingRequestBetweenTheSamePair() {
            when(userRepository.findById(2L)).thenReturn(Optional.of(ben));
            when(profileRepository.existsById(1L)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(2L, 10L, SkillType.TEACH)).thenReturn(true);
            when(userSkillRepository.existsByUserIdAndSkillIdAndType(1L, 20L, SkillType.TEACH)).thenReturn(true);
            when(requestRepository.existsBetween(1L, 2L, RequestStatus.PENDING)).thenReturn(true);

            assertThatThrownBy(() -> service.send(1L, annToBen)).isInstanceOf(ConflictException.class);
            verify(requestRepository, never()).save(any());
        }

        private ExchangeRequest savedRequest() {
            ExchangeRequest saved = request(99L, ann, ben, guitar, RequestStatus.PENDING);
            saved.setOfferedSkill(maths);
            saved.setMessage("Hi Ben!");
            return saved;
        }
    }

    @Nested
    class Respond {

        // A pending request from Ann (id 1) to Ben (id 2)
        private final ExchangeRequest pending = request(5L, ann, ben, guitar, RequestStatus.PENDING);

        @Test
        void recipientCanAcceptAndThenSeesTheSendersContactDetails() {
            when(requestRepository.findWithDetailsById(5L)).thenReturn(Optional.of(pending));
            when(profileRepository.findByUserIdIn(anyCollection())).thenReturn(List.of(profile(ann, "Colombo")));

            ExchangeRequestResponse response = service.accept(2L, 5L);

            assertThat(pending.getStatus()).isEqualTo(RequestStatus.ACCEPTED);
            assertThat(pending.getRespondedAt()).isNotNull();
            assertThat(response.contact().email()).isEqualTo("ann@example.com");
            assertThat(response.contact().phone()).isEqualTo("0771234567");
        }

        @Test
        void recipientCanDecline() {
            when(requestRepository.findWithDetailsById(5L)).thenReturn(Optional.of(pending));

            ExchangeRequestResponse response = service.decline(2L, 5L);

            assertThat(response.status()).isEqualTo(RequestStatus.DECLINED);
            assertThat(response.contact()).isNull();
        }

        @Test
        void senderCannotAcceptTheirOwnRequest() {
            when(requestRepository.findWithDetailsById(5L)).thenReturn(Optional.of(pending));

            // NotFound rather than Forbidden, so outsiders can't tell the request exists
            assertThatThrownBy(() -> service.accept(1L, 5L)).isInstanceOf(NotFoundException.class);
            assertThat(pending.getStatus()).isEqualTo(RequestStatus.PENDING);
        }

        @Test
        void aRequestCanOnlyBeAnsweredOnce() {
            pending.setStatus(RequestStatus.DECLINED);
            when(requestRepository.findWithDetailsById(5L)).thenReturn(Optional.of(pending));

            assertThatThrownBy(() -> service.accept(2L, 5L))
                    .isInstanceOf(ConflictException.class)
                    .hasMessage("This request has already been declined.");
        }

        @Test
        void senderCanCancelButRecipientCannot() {
            when(requestRepository.findWithDetailsById(5L)).thenReturn(Optional.of(pending));

            assertThatThrownBy(() -> service.cancel(2L, 5L)).isInstanceOf(NotFoundException.class);

            assertThat(service.cancel(1L, 5L).status()).isEqualTo(RequestStatus.CANCELLED);
        }

        @Test
        void unknownRequestIsNotFound() {
            when(requestRepository.findWithDetailsById(404L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.accept(2L, 404L)).isInstanceOf(NotFoundException.class);
        }
    }
}
