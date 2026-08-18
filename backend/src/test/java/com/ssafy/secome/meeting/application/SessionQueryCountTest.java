package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.Session;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * SessionResult 가 goals 를 복사하면서 세션마다 session_goal 조회가 따로 나가게 됐고,
 * Session.goals 의 @BatchSize 가 그걸 한 쿼리로 묶는다.
 *
 * 그 두 가지가 유지되는지 쿼리 수로 확인한다. @BatchSize 가 사라지거나
 * 조회 메서드에 fetch join 이 끼어들면 여기서 걸린다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import({SessionService.class, SessionStartService.class, SessionEndService.class,
        MeetingParticipationReader.class, ProjectMembershipReader.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SessionQueryCountTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 1L;

    // 프로젝트 멤버 확인(회의 + project_member) + 세션 목록 + goals 배치 1회.
    // 회의는 멤버 확인에서 이미 읽어 영속성 컨텍스트에 있으므로 startAt 을 볼 때 다시 안 읽는다.
    private static final long GET_SESSIONS_QUERY_COUNT = 4;

    // 프로젝트 멤버 확인(회의 + project_member) + 세션 목록 + current/next 두 건의 goals 배치 1회.
    private static final long GET_PROGRESS_QUERY_COUNT = 4;

    // 호스트 확인 + 세션 조회 + 대상 세션의 goals + 상태 UPDATE.
    private static final long START_QUERY_COUNT = 4;
    private static final long END_QUERY_COUNT = 4;

    @Autowired
    private SessionService sessionService;

    @Autowired
    private SessionStartService sessionStartService;

    @Autowired
    private SessionEndService sessionEndService;

    // 녹음은 LiveKit 호출이라 쿼리 수와 무관하다.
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
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    private Long givenMeetingWithHost() {
        Instant now = Instant.now();
        Meeting meeting = meetingRepository.saveAndFlush(
                Meeting.create(PROJECT_ID, "킥오프", now.plus(1, ChronoUnit.HOURS), now));
        meetingParticipantRepository.saveAndFlush(MeetingParticipant.host(meeting.getId(), MEMBER_ID));
        givenProjectMember();
        return meeting.getId();
    }

    // 트랜잭션 없이(NOT_SUPPORTED) 도는 클래스라 테스트끼리 DB 를 공유한다.
    // 프로젝트는 하나로 두고, (project_id, member_id) 유니크 제약에 걸리지 않게 한 번만 넣는다.
    private void givenProjectMember() {
        if (!projectMemberRepository.existsByProjectIdAndMemberId(PROJECT_ID, MEMBER_ID)) {
            projectMemberRepository.saveAndFlush(ProjectMember.leader(PROJECT_ID, MEMBER_ID));
        }
    }

    private List<Session> givenSessions(Long meetingId, int count) {
        return sessionRepository.saveAll(IntStream.rangeClosed(1, count)
                .mapToObj(i -> Session.create(meetingId, "주제" + i, 10, List.of("목표" + i)))
                .toList());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 5, 10})
    @DisplayName("조회는 세션이 몇 개든 같은 쿼리 수로 끝난다")
    void 조회_쿼리수(int sessionCount) {
        Long meetingId = givenMeetingWithHost();
        givenSessions(meetingId, sessionCount);

        statistics().clear();
        sessionService.getSessions(meetingId, MEMBER_ID);

        assertThat(statistics().getPrepareStatementCount()).isEqualTo(GET_SESSIONS_QUERY_COUNT);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 5, 10})
    @DisplayName("진행 상태 조회는 세션이 몇 개든 같은 쿼리 수로 끝난다")
    void 진행상태_쿼리수(int sessionCount) {
        Long meetingId = givenMeetingWithHost();
        Long firstSessionId = givenSessions(meetingId, sessionCount).get(0).getId();
        sessionStartService.start(meetingId, firstSessionId, MEMBER_ID);

        statistics().clear();
        sessionService.getProgress(meetingId, MEMBER_ID);

        assertThat(statistics().getPrepareStatementCount()).isEqualTo(GET_PROGRESS_QUERY_COUNT);
    }

    @Test
    @DisplayName("시작은 회의에 세션이 많아도 대상 세션의 goals 만 읽는다")
    void 시작_쿼리수() {
        Long meetingId = givenMeetingWithHost();
        Long sessionId = givenSessions(meetingId, 10).get(0).getId();

        statistics().clear();
        sessionStartService.start(meetingId, sessionId, MEMBER_ID);

        assertThat(statistics().getPrepareStatementCount()).isEqualTo(START_QUERY_COUNT);
    }

    @Test
    @DisplayName("종료는 회의에 세션이 많아도 대상 세션의 goals 만 읽는다")
    void 종료_쿼리수() {
        Long meetingId = givenMeetingWithHost();
        Long sessionId = givenSessions(meetingId, 10).get(0).getId();
        sessionStartService.start(meetingId, sessionId, MEMBER_ID);

        statistics().clear();
        sessionEndService.end(meetingId, sessionId, MEMBER_ID);

        assertThat(statistics().getPrepareStatementCount()).isEqualTo(END_QUERY_COUNT);
    }
}
