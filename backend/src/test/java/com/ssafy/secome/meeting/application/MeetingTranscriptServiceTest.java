package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.MeetingTranscriptStatus;
import com.ssafy.secome.meeting.domain.MeetingUtterance;
import com.ssafy.secome.meeting.domain.RecordingStatus;
import com.ssafy.secome.meeting.domain.SessionRepository;
import com.ssafy.secome.meeting.domain.SessionTranscriptProgress;
import com.ssafy.secome.meeting.domain.SessionUtterance;
import com.ssafy.secome.meeting.domain.SessionUtteranceRepository;
import com.ssafy.secome.meeting.domain.TranscriptionStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class MeetingTranscriptServiceTest {

    private static final Long 회의 = 1L;
    private static final Long 요청자 = 7L;
    private static final Instant BASE = Instant.parse("2026-07-31T01:00:00Z");
    private static final SessionTranscriptProgress 변환완료 =
            new SessionTranscriptProgress(RecordingStatus.COMPLETED, TranscriptionStatus.COMPLETED);
    private static final SessionTranscriptProgress 변환중 =
            new SessionTranscriptProgress(RecordingStatus.COMPLETED, TranscriptionStatus.RUNNING);

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private SessionUtteranceRepository sessionUtteranceRepository;

    @Mock
    private MeetingParticipationReader meetingParticipationReader;

    @InjectMocks
    private MeetingTranscriptService meetingTranscriptService;

    private MeetingUtterance 발화(long id, long offsetSeconds) {
        return new MeetingUtterance(
                id, 100L, BASE.plusSeconds(offsetSeconds), BASE.plusSeconds(offsetSeconds + 4), "발화 " + id);
    }

    private void 팀원이다() {
        given(meetingParticipationReader.isProjectMember(회의, 요청자)).willReturn(true);
    }

    private void 전사_완료된_회의다() {
        given(sessionRepository.findTranscriptProgressByMeetingId(회의)).willReturn(List.of(변환완료));
    }

    private void 첫_페이지에서(int limit, List<MeetingUtterance> found) {
        given(sessionUtteranceRepository.findPageByMeetingId(
                        eq(회의), isNull(), isNull(), isNull(), eq(PageRequest.of(0, limit))))
                .willReturn(found);
    }

    @Test
    @DisplayName("회의에 참가하지 않았어도 프로젝트 팀원이면 읽을 수 있다")
    void 팀원이면_조회() {
        팀원이다();
        전사_완료된_회의다();
        첫_페이지에서(3, List.of(발화(1L, 0), 발화(2L, 5)));

        MeetingTranscriptResult result = meetingTranscriptService.read(회의, 요청자, null, null, 2);

        assertThat(result.status()).isEqualTo(MeetingTranscriptStatus.READY);
        assertThat(result.utterances()).extracting(MeetingUtterance::id).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("팀원이 아니면 거절한다")
    void 남의_회의() {
        given(meetingParticipationReader.isProjectMember(회의, 요청자)).willReturn(false);
        given(meetingRepository.existsById(회의)).willReturn(true);

        assertThatThrownBy(() -> meetingTranscriptService.read(회의, 요청자, null, null, 100))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("없는 회의는 남의 회의와 구분해 알린다")
    void 없는_회의() {
        given(meetingParticipationReader.isProjectMember(회의, 요청자)).willReturn(false);
        given(meetingRepository.existsById(회의)).willReturn(false);

        assertThatThrownBy(() -> meetingTranscriptService.read(회의, 요청자, null, null, 100))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("다른 회의의 안건으로는 조회할 수 없다")
    void 남의_안건() {
        팀원이다();
        given(sessionRepository.existsByIdAndMeetingId(99L, 회의)).willReturn(false);

        assertThatThrownBy(() -> meetingTranscriptService.read(회의, 요청자, 99L, null, 100))
                .isInstanceOf(SessionNotInMeetingException.class);
    }

    @Test
    @DisplayName("커서가 가리키는 발화가 사라졌으면 커서 없이 다시 요청하라고 알린다")
    void 사라진_커서() {
        팀원이다();
        given(sessionUtteranceRepository.findById(42L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> meetingTranscriptService.read(회의, 요청자, null, 42L, 100))
                .isInstanceOf(TranscriptCursorNotFoundException.class);
    }

    @Test
    @DisplayName("커서를 주면 그 발화의 시각부터 다시 읽는다")
    void 커서_이후_조회() {
        팀원이다();
        전사_완료된_회의다();
        given(sessionUtteranceRepository.findById(1L))
                .willReturn(Optional.of(SessionUtterance.of(9L, BASE, BASE.plusSeconds(4), "이전 페이지 마지막")));
        given(sessionUtteranceRepository.findPageByMeetingId(
                        eq(회의), isNull(), eq(BASE), eq(1L), eq(PageRequest.of(0, 3))))
                .willReturn(List.of(발화(2L, 5)));

        MeetingTranscriptResult result = meetingTranscriptService.read(회의, 요청자, null, 1L, 2);

        assertThat(result.utterances()).extracting(MeetingUtterance::id).containsExactly(2L);
    }

    @Test
    @DisplayName("한 건 더 읽혔으면 다음 페이지가 있다고 알리고 그 한 건은 돌려주지 않는다")
    void 다음_페이지_있음() {
        팀원이다();
        전사_완료된_회의다();
        첫_페이지에서(3, List.of(발화(1L, 0), 발화(2L, 5), 발화(3L, 10)));

        MeetingTranscriptResult result = meetingTranscriptService.read(회의, 요청자, null, null, 2);

        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isEqualTo(2L);
        assertThat(result.utterances()).extracting(MeetingUtterance::id).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("마지막 페이지면 커서를 주지 않는다")
    void 마지막_페이지() {
        팀원이다();
        전사_완료된_회의다();
        첫_페이지에서(3, List.of(발화(1L, 0)));

        MeetingTranscriptResult result = meetingTranscriptService.read(회의, 요청자, null, null, 2);

        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
    }

    @Test
    @DisplayName("발화가 없어도 상태는 알려준다 — 처리 전인지 발언이 없었는지를 구분해야 한다")
    void 발화_없음() {
        팀원이다();
        given(sessionRepository.findTranscriptProgressByMeetingId(회의)).willReturn(List.of(변환중));
        첫_페이지에서(101, List.of());

        MeetingTranscriptResult result = meetingTranscriptService.read(회의, 요청자, null, null, 100);

        assertThat(result.status()).isEqualTo(MeetingTranscriptStatus.PROCESSING);
        assertThat(result.utterances()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    @Test
    @DisplayName("size 가 너무 크면 500건으로 자른다")
    void size_상한() {
        팀원이다();
        전사_완료된_회의다();
        첫_페이지에서(MeetingTranscriptService.MAX_PAGE_SIZE + 1, List.of(발화(1L, 0)));

        assertThat(meetingTranscriptService.read(회의, 요청자, null, null, 10_000).utterances()).hasSize(1);
    }

    @Test
    @DisplayName("size 가 0 이하면 1건은 읽는다 — 0건을 요청해 페이지가 멈추지 않게 한다")
    void size_하한() {
        팀원이다();
        전사_완료된_회의다();
        첫_페이지에서(2, List.of(발화(1L, 0)));

        assertThat(meetingTranscriptService.read(회의, 요청자, null, null, 0).utterances()).hasSize(1);
    }
}
