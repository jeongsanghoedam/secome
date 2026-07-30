package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SessionTest {

    @Test
    @DisplayName("주제가 비면 예외")
    void 빈_주제() {
        assertThatThrownBy(() -> Session.create(10L, " ", 20, List.of("목표")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("소요 시간이 3분 미만이면 예외")
    void 소요시간_3분_미만() {
        assertThatThrownBy(() -> Session.create(10L, "주제", 2, List.of("목표")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("목표가 하나도 없으면 예외")
    void 빈_목표목록() {
        assertThatThrownBy(() -> Session.create(10L, "주제", 20, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("목표가 10개를 넘으면 예외")
    void 목표_10개_초과() {
        assertThatThrownBy(() -> Session.create(10L, "주제", 20, Collections.nCopies(11, "목표")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("목표 항목이 공백이면 예외")
    void 공백_목표() {
        assertThatThrownBy(() -> Session.create(10L, "주제", 20, List.of("정상", " ")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("생성 직후 세션은 NOT_STARTED 상태다")
    void 생성_직후_NOT_STARTED() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));

        assertThat(session.getStatus()).isEqualTo(SessionStatus.NOT_STARTED);
        assertThat(session.getStartedAt()).isNull();
        assertThat(session.getEndedAt()).isNull();
    }

    @Test
    @DisplayName("시작하면 IN_PROGRESS로 바뀌고 startedAt이 채워진다")
    void 시작() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));
        Instant now = Instant.parse("2026-07-29T00:00:00Z");

        session.start(now);

        assertThat(session.getStatus()).isEqualTo(SessionStatus.IN_PROGRESS);
        assertThat(session.getStartedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("이미 시작한 세션을 다시 시작하면 예외")
    void 이미_시작한_세션_재시작_예외() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));
        session.start(Instant.now());

        assertThatThrownBy(() -> session.start(Instant.now()))
                .isInstanceOf(SessionNotModifiableException.class);
    }

    @Test
    @DisplayName("종료된 세션을 다시 시작하면 예외")
    void 종료된_세션_재시작_예외() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));
        session.start(Instant.now());
        session.end(Instant.now());

        assertThatThrownBy(() -> session.start(Instant.now()))
                .isInstanceOf(SessionNotModifiableException.class);
    }

    @Test
    @DisplayName("진행 중인 세션을 종료하면 ENDED로 바뀌고 endedAt이 채워진다")
    void 종료() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));
        session.start(Instant.now());
        Instant now = Instant.parse("2026-07-29T01:00:00Z");

        session.end(now);

        assertThat(session.getStatus()).isEqualTo(SessionStatus.ENDED);
        assertThat(session.getEndedAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("시작하지 않은 세션을 종료하면 예외")
    void 시작안한_세션_종료_예외() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));

        assertThatThrownBy(() -> session.end(Instant.now()))
                .isInstanceOf(SessionNotModifiableException.class);
    }

    @Test
    @DisplayName("이미 종료된 세션을 다시 종료하면 예외")
    void 이미_종료된_세션_재종료_예외() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));
        session.start(Instant.now());
        session.end(Instant.now());

        assertThatThrownBy(() -> session.end(Instant.now()))
                .isInstanceOf(SessionNotModifiableException.class);
    }

    @Test
    @DisplayName("recordSummary()는 요약을 기록한다")
    void 요약_기록() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));

        session.recordSummary("AI가 만든 요약");

        assertThat(session.getSummary()).isEqualTo("AI가 만든 요약");
    }

    @Test
    @DisplayName("recordSummary()는 빈 값이면 예외")
    void 빈_요약() {
        Session session = Session.create(10L, "주제", 20, List.of("목표"));

        assertThatThrownBy(() -> session.recordSummary(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
