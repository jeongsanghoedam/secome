package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MeetingPrepTest {

    private Session session(int durationMinutes) {
        return Session.create(10L, "주제", durationMinutes, List.of("목표"));
    }

    @Test
    @DisplayName("토픽이 하나도 없으면 예외")
    void 빈_토픽() {
        assertThatThrownBy(() -> MeetingPrep.of(List.of(), Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("소요 시간 합은 세션 소요시간의 총합이다")
    void 소요시간_합() {
        MeetingPrep prep = MeetingPrep.of(List.of(session(20), session(30)), Set.of());

        assertThat(prep.totalDurationMinutes()).isEqualTo(50);
    }

    @Test
    @DisplayName("연관 문서는 검증 없이 그대로 보유한다")
    void 연관문서_보유() {
        MeetingPrep prep = MeetingPrep.of(List.of(session(20)), Set.of(101L, 102L));

        assertThat(prep.getReferenceDocumentIds()).containsExactlyInAnyOrder(101L, 102L);
    }

    @Test
    @DisplayName("연관 문서가 null 이면 빈 집합으로 둔다")
    void 연관문서_null() {
        MeetingPrep prep = MeetingPrep.of(List.of(session(20)), null);

        assertThat(prep.getReferenceDocumentIds()).isEmpty();
    }
}
