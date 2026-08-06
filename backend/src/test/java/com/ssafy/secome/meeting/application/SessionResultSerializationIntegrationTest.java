package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Session.goals는 lazy 로딩으로 동작한다.
 *
 * 영속성 컨텍스트(현재는 트랜잭션과 생명주기가 같음)을 벗어날 때,
 * application 을 벗어나는 Result 는 영속 컬렉션 참조를 담지 않고
 * 조회 전략이 바뀌어도 직렬화는 깨지지 않음을 보장하는 테스트
 */
@DataJpaTest
@Import({SessionService.class, SessionStartService.class, SessionEndService.class,
        MeetingParticipationReader.class, ProjectMembershipReader.class})
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SessionResultSerializationIntegrationTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 1L;

    @Autowired
    private SessionService sessionService;

    @Autowired
    private SessionStartService sessionStartService;

    @Autowired
    private SessionEndService sessionEndService;

    @MockitoBean
    private SessionRecorder sessionRecorder;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private MeetingParticipantRepository meetingParticipantRepository;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private ObjectMapper objectMapper;

    private Long givenMeetingWithHost() {
        Instant now = Instant.now();
        Meeting meeting = meetingRepository.saveAndFlush(
                Meeting.create(PROJECT_ID, "킥오프", now.plus(1, ChronoUnit.HOURS), now));
        meetingParticipantRepository.saveAndFlush(MeetingParticipant.host(meeting.getId(), MEMBER_ID));
        if (!projectMemberRepository.existsByProjectIdAndMemberId(PROJECT_ID, MEMBER_ID)) {
            // 트랜잭션 없이 도는 클래스라 테스트끼리 DB 를 공유한다 — 유니크 제약 때문에 한 번만 넣는다.
            projectMemberRepository.saveAndFlush(ProjectMember.leader(PROJECT_ID, MEMBER_ID));
        }
        return meeting.getId();
    }

    // 저장 후 반환된 엔티티는 이 시점에 이미 detach 된다(테스트 트랜잭션이 꺼져 있으므로).
    // 조회 경로는 뒤에서 DB 를 새로 읽으므로, 거기서 나온 goals 는 미초기화 상태다.
    private List<Session> givenSessions(Long meetingId) {
        return sessionRepository.saveAll(List.of(
                Session.create(meetingId, "주제A", 20, List.of("목표1", "목표2")),
                Session.create(meetingId, "주제B", 30, List.of("목표3"))));
    }

    @Test
    @DisplayName("조회한 세션 계획을 트랜잭션 밖에서 직렬화해도 goals 가 그대로 나온다")
    void 조회_직렬화() throws Exception {
        Long meetingId = givenMeetingWithHost();
        givenSessions(meetingId);

        SessionPlanResult result = sessionService.getSessions(meetingId, MEMBER_ID);

        assertGoalsSerialized(result);
    }

    @Test
    @DisplayName("새로 만든 세션 계획을 트랜잭션 밖에서 직렬화해도 goals 가 그대로 나온다")
    void 교체_직렬화() throws Exception {
        Long meetingId = givenMeetingWithHost();

        SessionPlanResult result = sessionService.replace(new SetSessionsCommand(
                meetingId,
                MEMBER_ID,
                List.of(
                        new SetSessionsCommand.Item("주제A", 20, List.of("목표1", "목표2")),
                        new SetSessionsCommand.Item("주제B", 30, List.of("목표3")))));

        assertGoalsSerialized(result);
    }

    @Test
    @DisplayName("시작한 세션을 트랜잭션 밖에서 직렬화해도 goals 가 그대로 나온다")
    void 시작_직렬화() throws Exception {
        Long meetingId = givenMeetingWithHost();
        Long sessionId = givenSessions(meetingId).get(0).getId();

        SessionResult result = sessionStartService.start(meetingId, sessionId, MEMBER_ID);

        assertGoalsSerialized(result);
    }

    @Test
    @DisplayName("종료한 세션을 트랜잭션 밖에서 직렬화해도 goals 가 그대로 나온다")
    void 종료_직렬화() throws Exception {
        Long meetingId = givenMeetingWithHost();
        Long sessionId = givenSessions(meetingId).get(0).getId();
        sessionStartService.start(meetingId, sessionId, MEMBER_ID);

        SessionResult result = sessionEndService.end(meetingId, sessionId, MEMBER_ID);

        assertGoalsSerialized(result);
    }

    // 직렬화가 던지지 않는 것만으로는 부족하다. @JsonIgnore 로 goals 를 빼도 통과해 버리기 때문에,
    // 실제로 목표 값이 JSON 에 실렸는지까지 확인한다.
    private void assertGoalsSerialized(SessionPlanResult result) throws Exception {
        assertThatCode(() -> objectMapper.writeValueAsString(result)).doesNotThrowAnyException();

        JsonNode sessions = objectMapper.readTree(objectMapper.writeValueAsString(result)).path("sessions");
        assertThat(goals(sessions.get(0))).containsExactly("목표1", "목표2");
        assertThat(goals(sessions.get(1))).containsExactly("목표3");
    }

    private void assertGoalsSerialized(SessionResult result) throws Exception {
        assertThatCode(() -> objectMapper.writeValueAsString(result)).doesNotThrowAnyException();

        assertThat(goals(objectMapper.readTree(objectMapper.writeValueAsString(result))))
                .containsExactly("목표1", "목표2");
    }

    private List<String> goals(JsonNode session) {
        List<String> values = new ArrayList<>();
        session.path("goals").forEach(goal -> values.add(goal.asText()));
        return values;
    }
}
