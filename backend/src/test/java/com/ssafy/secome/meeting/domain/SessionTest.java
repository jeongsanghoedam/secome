package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
