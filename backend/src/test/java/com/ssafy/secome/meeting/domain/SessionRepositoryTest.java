package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class SessionRepositoryTest {

    @Autowired
    private SessionRepository sessionRepository;

    @Test
    @DisplayName("세션을 저장하고 회의별로 조회한다")
    void 저장_후_회의별_조회() {
        sessionRepository.saveAll(List.of(
                Session.create(10L, "주제A", 20, List.of("목표1")),
                Session.create(10L, "주제B", 30, List.of("목표2")),
                Session.create(11L, "주제C", 15, List.of("목표3")))
        );

        List<Session> found = sessionRepository.findByMeetingId(10L);

        assertThat(found)
                .extracting(Session::getTopic)
                .containsExactlyInAnyOrder("주제A", "주제B");
    }

    @Test
    @DisplayName("회의별로 세션을 삭제한다")
    void 회의별_삭제() {
        sessionRepository.saveAll(List.of(
                Session.create(10L, "주제A", 20, List.of("목표1")),
                Session.create(11L, "주제C", 15, List.of("목표3")))
        );

        sessionRepository.deleteByMeetingId(10L);

        assertThat(sessionRepository.findByMeetingId(10L)).isEmpty();
        assertThat(sessionRepository.findByMeetingId(11L)).hasSize(1);
    }

    @Test
    @DisplayName("id 오름차순(등록 순서)으로 정렬해 반환한다")
    void id_순서로_정렬() {
        Session first = sessionRepository.save(Session.create(10L, "주제A", 20, List.of("목표1")));
        Session second = sessionRepository.save(Session.create(10L, "주제B", 30, List.of("목표2")));

        List<Session> found = sessionRepository.findByMeetingIdOrderById(10L);

        assertThat(found).extracting(Session::getId).containsExactly(first.getId(), second.getId());
    }
}
