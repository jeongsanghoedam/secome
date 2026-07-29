package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.domain.RecordingStatus;
import com.ssafy.secome.meeting.domain.SessionRecording;
import com.ssafy.secome.meeting.domain.SessionRecordingRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SessionRecorderTest {

    private static final Long MEETING_ID = 10L;
    private static final Long SESSION_ID = 100L;
    private static final String RECORDING_ID = "EG_abc";

    @Mock
    private RoomRecorder roomRecorder;

    @Mock
    private SessionRecordingRepository sessionRecordingRepository;

    @InjectMocks
    private SessionRecorder sessionRecorder;

    private SessionRecording recording() {
        return SessionRecording.start(SESSION_ID, RECORDING_ID);
    }

    @Test
    @DisplayName("녹음을 시작하면 돌려받은 식별자로 녹음을 기록한다")
    void 시작하면_기록한다() {
        when(roomRecorder.startAudioRecording(anyString(), anyString()))
                .thenReturn(Optional.of(RECORDING_ID));

        sessionRecorder.start(MEETING_ID, SESSION_ID);

        ArgumentCaptor<SessionRecording> saved = ArgumentCaptor.forClass(SessionRecording.class);
        verify(sessionRecordingRepository).save(saved.capture());
        assertThat(saved.getValue().getSessionId()).isEqualTo(SESSION_ID);
        assertThat(saved.getValue().getEgressId()).isEqualTo(RECORDING_ID);
    }

    @Test
    @DisplayName("그 회의의 방을, 회의와 세션이 드러나는 경로에 녹음한다")
    void 방과_경로를_넘긴다() {
        when(roomRecorder.startAudioRecording(anyString(), anyString()))
                .thenReturn(Optional.of(RECORDING_ID));

        sessionRecorder.start(MEETING_ID, SESSION_ID);

        verify(roomRecorder).startAudioRecording(MEETING_ID.toString(), "meetings/10/sessions/100");
    }

    @Test
    @DisplayName("녹음을 걸지 못해도 세션 시작을 막지 않는다")
    void 녹음_실패해도_진행한다() {
        when(roomRecorder.startAudioRecording(anyString(), anyString())).thenReturn(Optional.empty());

        assertThatNoException().isThrownBy(() -> sessionRecorder.start(MEETING_ID, SESSION_ID));

        verify(sessionRecordingRepository, never()).save(any());
    }

    @Test
    @DisplayName("정지하면 파일을 기다리는 상태로 바꾸고 정지를 요청한다")
    void 정지하면_요청한다() {
        SessionRecording recording = recording();
        when(sessionRecordingRepository.findBySessionId(SESSION_ID)).thenReturn(Optional.of(recording));

        sessionRecorder.stop(SESSION_ID);

        assertThat(recording.getStatus()).isEqualTo(RecordingStatus.STOPPING);
        verify(roomRecorder).stopRecording(RECORDING_ID);
    }

    @Test
    @DisplayName("녹음이 시작되지 않은 세션을 정지해도 아무 일도 일어나지 않는다")
    void 녹음_없는_세션_정지() {
        when(sessionRecordingRepository.findBySessionId(SESSION_ID)).thenReturn(Optional.empty());

        assertThatNoException().isThrownBy(() -> sessionRecorder.stop(SESSION_ID));

        verify(roomRecorder, never()).stopRecording(anyString());
    }

    @Test
    @DisplayName("이미 정지를 요청한 녹음은 다시 요청하지 않는다")
    void 정지_중복_요청_안함() {
        SessionRecording recording = recording();
        recording.requestStop();
        when(sessionRecordingRepository.findBySessionId(SESSION_ID)).thenReturn(Optional.of(recording));

        sessionRecorder.stop(SESSION_ID);

        verify(roomRecorder, never()).stopRecording(anyString());
    }
}
