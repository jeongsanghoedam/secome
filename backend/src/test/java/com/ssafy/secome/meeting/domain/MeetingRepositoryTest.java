package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class MeetingRepositoryTest {

    @Autowired
    private MeetingRepository meetingRepository;

    @Test
    @DisplayName("회의를 저장하고 그대로 다시 읽는다")
    void 저장_후_조회() {
        Meeting meeting = Meeting.create(1L, "킥오프", Instant.parse("2026-07-21T14:00:00Z"),
                Instant.parse("2026-07-21T14:00:00Z"));

        Long savedId = meetingRepository.saveAndFlush(meeting).getId();
        meetingRepository.flush();

        Meeting found = meetingRepository.findById(savedId).orElseThrow();
        assertThat(found.getProjectId()).isEqualTo(1L);
        assertThat(found.getTitle()).isEqualTo("킥오프");
        assertThat(found.getStartAt()).isEqualTo(Instant.parse("2026-07-21T14:00:00Z"));
        assertThat(found.getCreatedAt()).isNotNull();
    }
}
