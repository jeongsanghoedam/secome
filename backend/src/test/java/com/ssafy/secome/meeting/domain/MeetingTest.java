package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MeetingTest {

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "              "})
    @DisplayName("제목이 비면 예외")
    void 빈_제목(String title) {
        assertThatThrownBy(() -> Meeting.create(1L, title, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
