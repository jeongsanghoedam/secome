package com.ssafy.secome.minutes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.meeting.application.MeetingParticipationReader;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

// NOT_SUPPORTED로 테스트 트랜잭션을 꺼야 update() 이후 명시적 save() 없이도
// 실제로 DB에 반영되는지(더티 체킹만으로 충분한지)가 진짜로 검증된다.
@DataJpaTest
@Import(MeetingMinutesService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MeetingMinutesServiceIntegrationTest {

    @Autowired
    private MeetingMinutesRepository meetingMinutesRepository;

    @Autowired
    private MeetingMinutesService meetingMinutesService;

    @MockitoBean
    private MeetingParticipationReader meetingParticipationReader;

    @Test
    @DisplayName("조회는 실제로 저장된 값을 그대로 반환한다")
    void 조회_실제_DB_왕복() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        meetingMinutesRepository.saveAndFlush(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L));

        MeetingMinutesResult result = meetingMinutesService.getMinutes(10L, 1L);

        assertThat(result.title()).isEqualTo("1차 회의록");
        assertThat(result.content()).isEqualTo("본문");
    }

    @Test
    @DisplayName("수정은 명시적 save() 없이도 더티 체킹만으로 DB에 실제 반영된다")
    void 수정_명시적_save_없이도_반영() {
        given(meetingParticipationReader.isProjectMember(20L, 2L)).willReturn(true);
        meetingMinutesRepository.saveAndFlush(MeetingMinutes.create(20L, "1차 회의록", "본문", 1L));

        meetingMinutesService.updateMinutes(
                new UpdateMeetingMinutesCommand(20L, 2L, "수정된 제목", "수정된 본문"));

        // 서비스 트랜잭션과 별개로 새로 조회해서, 실제로 커밋된 값인지 확인한다.
        MeetingMinutes persisted = meetingMinutesRepository.findByMeetingId(20L).orElseThrow();
        assertThat(persisted.getTitle()).isEqualTo("수정된 제목");
        assertThat(persisted.getContent()).isEqualTo("수정된 본문");
    }
}
