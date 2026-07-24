package com.ssafy.secome.minutes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@DataJpaTest
class MeetingMinutesRepositoryTest {

    @Autowired
    private MeetingMinutesRepository meetingMinutesRepository;

    @Autowired
    private TestEntityManager entityManager;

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

    @Test
    @DisplayName("낡은 버전으로 저장하면 낙관적 락 충돌 예외가 난다")
    void 낙관적_락_충돌() {
        MeetingMinutes saved = meetingMinutesRepository.saveAndFlush(MeetingMinutes.create(30L, "제목", "본문", 1L));
        entityManager.clear();

        MeetingMinutes staleReader = meetingMinutesRepository.findById(saved.getId()).orElseThrow();
        entityManager.detach(staleReader);

        MeetingMinutes freshReader = meetingMinutesRepository.findById(saved.getId()).orElseThrow();
        freshReader.update("먼저 저장된 제목", "먼저 저장된 본문");
        meetingMinutesRepository.saveAndFlush(freshReader);

        staleReader.update("낡은 버전으로 덮어쓰려는 제목", "본문");
        assertThatThrownBy(() -> meetingMinutesRepository.saveAndFlush(staleReader))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
