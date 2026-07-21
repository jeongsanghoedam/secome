package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SessionTest {

    @Test
    @DisplayName("주제가 비면 예외")
    void 빈_주제() {
        assertThatThrownBy(() -> Session.create(" ", 20, List.of("목표")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("소요 시간이 0 이하면 예외")
    void 잘못된_소요시간() {
        assertThatThrownBy(() -> Session.create("주제", 0, List.of("목표")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("목표가 하나도 없으면 예외")
    void 빈_목표목록() {
        assertThatThrownBy(() -> Session.create("주제", 20, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("목표 항목이 공백이면 예외")
    void 공백_목표() {
        assertThatThrownBy(() -> Session.create("주제", 20, List.of("정상", " ")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
