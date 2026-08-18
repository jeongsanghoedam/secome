package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProjectAssistantServiceTest {

    private static final AssistantQuestion QUESTION = new AssistantQuestion(7L, 42L, "로그인 정책이 뭐야?");

    private final ProjectMembershipReader membershipReader = mock(ProjectMembershipReader.class);
    private final ProjectAssistant assistant = mock(ProjectAssistant.class);
    private final AiCallLimiter limiter = mock(AiCallLimiter.class);
    private final ProjectAssistantService service =
            new ProjectAssistantService(membershipReader, assistant, limiter);

    @Test
    @DisplayName("멤버의 질문은 어시스턴트에게 넘기고 답을 그대로 돌려준다")
    void 멤버() {
        when(membershipReader.isMember(7L, 42L)).thenReturn(true);
        when(assistant.answer(QUESTION)).thenReturn("구글 로그인만 지원합니다.");

        assertThat(service.answer(QUESTION)).isEqualTo("구글 로그인만 지원합니다.");
    }

    @Test
    @DisplayName("비멤버의 질문은 AI 서버까지 가지 않는다")
    void 비멤버() {
        when(membershipReader.isMember(7L, 42L)).thenReturn(false);

        assertThatThrownBy(() -> service.answer(QUESTION))
                .isInstanceOf(NotProjectMemberException.class);
        // AI 서버는 비멤버에게도 200과 자연어 거절을 돌려준다. 거기까지 보내면 오류로 구분할 수 없다.
        verify(assistant, never()).answer(any());
    }

    @Test
    @DisplayName("비멤버는 자기 AI 한도를 잃지 않는다")
    void 비멤버는_한도를_쓰지_않는다() {
        when(membershipReader.isMember(7L, 42L)).thenReturn(false);

        assertThatThrownBy(() -> service.answer(QUESTION))
                .isInstanceOf(NotProjectMemberException.class);

        // 남의 프로젝트 번호를 찍어 본 사람이 한도를 잃으면 엉뚱한 곳에서 막힌다.
        verify(limiter, never()).requireWithinLimit(any());
    }

    @Test
    @DisplayName("한도를 넘으면 AI 서버까지 가지 않는다")
    void 한도_초과() {
        when(membershipReader.isMember(7L, 42L)).thenReturn(true);
        doThrow(new AiCallRateExceededException(42L, Duration.ofSeconds(42))).when(limiter).requireWithinLimit(42L);

        assertThatThrownBy(() -> service.answer(QUESTION))
                .isInstanceOf(AiCallRateExceededException.class);

        verify(assistant, never()).answer(any());
    }
}
