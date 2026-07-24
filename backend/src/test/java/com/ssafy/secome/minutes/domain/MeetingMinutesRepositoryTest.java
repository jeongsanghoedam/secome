package com.ssafy.secome.minutes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class MeetingMinutesRepositoryTest {

    @Autowired
    private MeetingMinutesRepository meetingMinutesRepository;

    @Test
    @DisplayName("meetingId로 저장된 회의록을 조회한다")
    void 회의록_조회() {
        meetingMinutesRepository.save(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L));

        Optional<MeetingMinutes> found = meetingMinutesRepository.findByMeetingId(10L);

        assertThat(found).isPresent();
        assertThat(found.get().getTitle()).isEqualTo("1차 회의록");
    }

    @Test
    @DisplayName("해당 회의의 회의록이 없으면 빈 값을 반환한다")
    void 회의록_없음() {
        Optional<MeetingMinutes> found = meetingMinutesRepository.findByMeetingId(999L);

        assertThat(found).isEmpty();
    }
}
