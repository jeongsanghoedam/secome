package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.meeting.domain.SessionStatus;
import io.livekit.server.RoomServiceClient;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import retrofit2.Call;
import retrofit2.Response;

// NOT_SUPPORTED로 테스트 트랜잭션을 꺼야 save() 사이 detach가 실제로 재현된다 — 안 그러면 반환값 재할당을 지워도 통과하는 위양성 테스트가 된다.
@DataJpaTest
@Import({MeetingEndService.class, SessionEndService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MeetingEndServiceIntegrationTest {

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private MeetingParticipantRepository meetingParticipantRepository;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private MeetingEndService meetingEndService;

    @MockitoBean
    private RoomServiceClient roomServiceClient;

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("선점 저장과 완료 저장이 각각 독립 트랜잭션으로 실행돼도 정상 완료된다")
    void 선점_저장과_완료_저장이_모두_성공한다() throws IOException {
        Meeting created = meetingRepository.saveAndFlush(Meeting.create(1L, "킥오프", Instant.now(), Instant.now()));
        Long meetingId = created.getId();
        Long initialVersion = created.getVersion();
        meetingParticipantRepository.saveAndFlush(MeetingParticipant.host(meetingId, 1L));

        Call<Void> call = mock(Call.class);
        when(call.execute()).thenReturn(Response.success(null));
        when(roomServiceClient.deleteRoom(meetingId.toString())).thenReturn(call);

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        assertThat(result.endedAt()).isNotNull();
        Meeting confirmed = meetingRepository.findById(meetingId).orElseThrow();
        assertThat(confirmed.isEnded()).isTrue();
        // DB 왕복 시 마이크로초 미만은 반올림/절삭될 수 있어 정확히 일치하지 않을 수 있다 — 근접성만 확인한다.
        assertThat(confirmed.getEndedAt()).isCloseTo(result.endedAt(), within(1, ChronoUnit.SECONDS));
        assertThat(confirmed.getVersion()).isEqualTo(initialVersion + 2);
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("deleteRoom 실패 후 재시도하면 선점 저장 없이 곧바로 완료까지 이어진다(실제 DB로 재현)")
    void deleteRoom_실패_후_재시도로_완료() throws IOException {
        Meeting created = meetingRepository.saveAndFlush(Meeting.create(1L, "킥오프", Instant.now(), Instant.now()));
        Long meetingId = created.getId();
        Long initialVersion = created.getVersion();
        meetingParticipantRepository.saveAndFlush(MeetingParticipant.host(meetingId, 1L));

        Call<Void> failingCall = mock(Call.class);
        when(failingCall.execute())
                .thenReturn(Response.error(500, ResponseBody.create("{}", MediaType.get("application/json"))));
        Call<Void> succeedingCall = mock(Call.class);
        when(succeedingCall.execute()).thenReturn(Response.success(null));
        when(roomServiceClient.deleteRoom(meetingId.toString())).thenReturn(failingCall, succeedingCall);

        assertThatThrownBy(() -> meetingEndService.end(meetingId, 1L))
                .isInstanceOf(LiveKitCommunicationException.class);
        Meeting afterFailure = meetingRepository.findById(meetingId).orElseThrow();
        assertThat(afterFailure.isEnding()).isTrue();
        assertThat(afterFailure.getEndedAt()).isNull();
        assertThat(afterFailure.getVersion()).isEqualTo(initialVersion + 1);

        MeetingEndResult result = meetingEndService.end(meetingId, 1L);

        Meeting confirmed = meetingRepository.findById(meetingId).orElseThrow();
        assertThat(confirmed.isEnded()).isTrue();
        assertThat(result.endedAt()).isNotNull();
        assertThat(confirmed.getVersion()).isEqualTo(initialVersion + 2);
        verify(roomServiceClient, times(2)).deleteRoom(meetingId.toString());
    }

    @SuppressWarnings("unchecked")
    @Test
    @DisplayName("회의를 종료하면 진행 중이던 세션은 ENDED 로 저장되고, 시작 전 세션은 그대로 남는다")
    void 회의_종료가_진행중_세션을_닫는다() throws IOException {
        Meeting created = meetingRepository.saveAndFlush(Meeting.create(1L, "킥오프", Instant.now(), Instant.now()));
        Long meetingId = created.getId();
        meetingParticipantRepository.saveAndFlush(MeetingParticipant.host(meetingId, 1L));

        Session running = Session.create(meetingId, "진행중 주제", 20, List.of("목표"));
        running.start(Instant.now());
        Long runningId = sessionRepository.saveAndFlush(running).getId();
        Long pendingId = sessionRepository
                .saveAndFlush(Session.create(meetingId, "다음 주제", 20, List.of("목표")))
                .getId();

        Call<Void> call = mock(Call.class);
        when(call.execute()).thenReturn(Response.success(null));
        when(roomServiceClient.deleteRoom(meetingId.toString())).thenReturn(call);

        meetingEndService.end(meetingId, 1L);

        assertThat(sessionRepository.findById(runningId).orElseThrow().getStatus())
                .isEqualTo(SessionStatus.ENDED);
        assertThat(sessionRepository.findById(runningId).orElseThrow().getEndedAt()).isNotNull();
        assertThat(sessionRepository.findById(pendingId).orElseThrow().getStatus())
                .isEqualTo(SessionStatus.NOT_STARTED);
    }
}
