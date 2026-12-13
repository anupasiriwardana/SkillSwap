package com.learnjava.skillswapapi.service;

import com.learnjava.skillswapapi.dto.member.ConnectionInfo;
import com.learnjava.skillswapapi.dto.member.ConnectionStatus;
import com.learnjava.skillswapapi.entity.RequestStatus;
import com.learnjava.skillswapapi.entity.Skill;
import com.learnjava.skillswapapi.entity.User;
import com.learnjava.skillswapapi.repository.ExchangeRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static com.learnjava.skillswapapi.support.TestData.request;
import static com.learnjava.skillswapapi.support.TestData.skill;
import static com.learnjava.skillswapapi.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConnectionServiceTest {

    @Mock ExchangeRequestRepository requestRepository;
    @InjectMocks ConnectionService connectionService;

    private final User ann = user(1L, "Ann");
    private final User ben = user(2L, "Ben");
    private final User cara = user(3L, "Cara");
    private final Skill guitar = skill(10L, "Guitar");

    @Test
    void describesTheRelationshipFromTheViewersSide() {
        when(requestRepository.findBetween(eq(1L), anyCollection(), anyCollection())).thenReturn(List.of(
                request(100L, ann, ben, guitar, RequestStatus.PENDING),    // Ann sent to Ben
                request(101L, cara, ann, guitar, RequestStatus.PENDING))); // Cara sent to Ann

        Map<Long, ConnectionInfo> result = connectionService.connectionsWith(1L, List.of(2L, 3L));

        assertThat(result.get(2L)).isEqualTo(new ConnectionInfo(ConnectionStatus.REQUEST_SENT, 100L));
        assertThat(result.get(3L)).isEqualTo(new ConnectionInfo(ConnectionStatus.REQUEST_RECEIVED, 101L));
    }

    @Test
    void anAcceptedRequestOutranksANewerPendingOne() {
        // Ann and Ben are connected (an old accepted request) and Ben has since sent another one
        when(requestRepository.findBetween(eq(1L), anyCollection(), anyCollection())).thenReturn(List.of(
                request(100L, ann, ben, guitar, RequestStatus.ACCEPTED),
                request(101L, ben, ann, guitar, RequestStatus.PENDING)));

        assertThat(connectionService.connectionWith(1L, 2L).status()).isEqualTo(ConnectionStatus.CONNECTED);
    }

    @Test
    void strangersHaveNoConnection() {
        when(requestRepository.findBetween(eq(1L), anyCollection(), anyCollection())).thenReturn(List.of());

        assertThat(connectionService.connectionWith(1L, 3L)).isEqualTo(ConnectionInfo.NONE);
    }

    @Test
    void skipsTheQueryWhenThereIsNobodyToCheck() {
        assertThat(connectionService.connectionsWith(1L, List.of())).isEmpty();
        verifyNoInteractions(requestRepository);
    }
}
