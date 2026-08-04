package com.ssafy.secome.minutes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.meeting.application.MeetingParticipationReader;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

@ExtendWith(MockitoExtension.class)
class MeetingMinutesServiceTest {

    @Mock
    private MeetingMinutesRepository meetingMinutesRepository;

    @Mock
    private MeetingParticipationReader meetingParticipationReader;

    @InjectMocks
    private MeetingMinutesService meetingMinutesService;

    @Test
    @DisplayName("참가 안 했어도 프로젝트 멤버면 회의록을 조회한다")
    void 조회_성공() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L)));

        MeetingMinutesResult result = meetingMinutesService.getMinutes(10L, 1L);

        assertThat(result.meetingId()).isEqualTo(10L);
        assertThat(result.title()).isEqualTo("1차 회의록");
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 조회 시 NotProjectMemberException")
    void 조회_프로젝트_멤버_아님() {
        given(meetingParticipationReader.isProjectMember(10L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingMinutesService.getMinutes(10L, 99L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("회의록이 없으면 조회 시 MeetingMinutesNotFoundException")
    void 조회_회의록_없음() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> meetingMinutesService.getMinutes(10L, 1L))
                .isInstanceOf(MeetingMinutesNotFoundException.class);
    }

    @Test
    @DisplayName("참가 안 했어도 프로젝트 멤버면 회의록을 수정한다")
    void 수정_성공() {
        given(meetingParticipationReader.isProjectMember(10L, 2L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L)));

        MeetingMinutesResult result = meetingMinutesService.updateMinutes(
                new UpdateMeetingMinutesCommand(10L, 2L, "수정된 제목", "수정된 본문"));

        assertThat(result.title()).isEqualTo("수정된 제목");
        assertThat(result.content()).isEqualTo("수정된 본문");
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 수정 시 NotProjectMemberException")
    void 수정_프로젝트_멤버_아님() {
        given(meetingParticipationReader.isProjectMember(10L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingMinutesService.updateMinutes(
                new UpdateMeetingMinutesCommand(10L, 99L, "제목", "본문")))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("회의록이 없으면 수정 시 MeetingMinutesNotFoundException")
    void 수정_회의록_없음() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> meetingMinutesService.updateMinutes(
                new UpdateMeetingMinutesCommand(10L, 1L, "제목", "본문")))
                .isInstanceOf(MeetingMinutesNotFoundException.class);
    }

    @Test
    @DisplayName("저장 시점에 낙관적 락 충돌이 나면 MeetingMinutesConflictException으로 변환한다")
    void 수정_낙관적_락_충돌() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L)));
        willThrow(new ObjectOptimisticLockingFailureException(MeetingMinutes.class, 1L))
                .given(meetingMinutesRepository).saveAndFlush(any());

        assertThatThrownBy(() -> meetingMinutesService.updateMinutes(
                new UpdateMeetingMinutesCommand(10L, 1L, "제목", "본문")))
                .isInstanceOf(MeetingMinutesConflictException.class);
    }

    @Test
    @DisplayName("삭제는 행을 지우지 않고 deleted_at 을 찍는다")
    void 삭제_성공() {
        MeetingMinutes minutes = MeetingMinutes.create(10L, "1차 회의록", "본문", 1L);
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L)).willReturn(Optional.of(minutes));

        meetingMinutesService.deleteMinutes(10L, 1L);

        assertThat(minutes.getDeletedAt()).isNotNull();
        verify(meetingMinutesRepository, never()).delete(any());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 삭제할 수 없다")
    void 삭제_프로젝트_멤버_아님() {
        given(meetingParticipationReader.isProjectMember(10L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingMinutesService.deleteMinutes(10L, 99L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("회의록이 없으면(이미 지워진 경우 포함) 삭제 시 MeetingMinutesNotFoundException")
    void 삭제_회의록_없음() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> meetingMinutesService.deleteMinutes(10L, 1L))
                .isInstanceOf(MeetingMinutesNotFoundException.class);
    }

    @Test
    @DisplayName("편집과 삭제가 겹치면 늦은 쪽이 MINUTES_002 를 받는다 — 수정과 같은 처리")
    void 삭제_낙관적_락_충돌() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L)));
        willThrow(new ObjectOptimisticLockingFailureException(MeetingMinutes.class, 1L))
                .given(meetingMinutesRepository).saveAndFlush(any());

        assertThatThrownBy(() -> meetingMinutesService.deleteMinutes(10L, 1L))
                .isInstanceOf(MeetingMinutesConflictException.class);
    }

    @Test
    @DisplayName("복구는 되살린 회의록 본문을 돌려준다 — 프론트가 재조회 없이 그린다")
    void 복구_성공() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.restoreByMeetingId(10L)).willReturn(1);
        given(meetingMinutesRepository.findByMeetingId(10L))
                .willReturn(Optional.of(MeetingMinutes.create(10L, "1차 회의록", "본문", 1L)));

        MeetingMinutesResult result = meetingMinutesService.restoreMinutes(10L, 1L);

        assertThat(result.title()).isEqualTo("1차 회의록");
    }

    @Test
    @DisplayName("복구할 삭제된 회의록이 없으면 404 — 살아 있는 회의록에 불러도, 생성된 적이 없어도 같다")
    void 복구_대상_없음() {
        given(meetingParticipationReader.isProjectMember(10L, 1L)).willReturn(true);
        given(meetingMinutesRepository.restoreByMeetingId(10L)).willReturn(0);

        assertThatThrownBy(() -> meetingMinutesService.restoreMinutes(10L, 1L))
                .isInstanceOf(MeetingMinutesNotFoundException.class);
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 복구할 수 없다")
    void 복구_프로젝트_멤버_아님() {
        given(meetingParticipationReader.isProjectMember(10L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingMinutesService.restoreMinutes(10L, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(meetingMinutesRepository, never()).restoreByMeetingId(any());
    }
}
