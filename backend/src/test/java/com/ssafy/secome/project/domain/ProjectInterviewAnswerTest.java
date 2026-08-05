package com.ssafy.secome.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProjectInterviewAnswerTest {

    private static ProjectInterviewAnswer 문답(String answerText) {
        return ProjectInterviewAnswer.create(1L, "건너뛴 질문", answerText, 0);
    }

    @Test
    @DisplayName("답이 비면 건너뛴 문항이다")
    void hasAnswer() {
        assertThat(문답("답변").hasAnswer()).isTrue();
        assertThat(문답(null).hasAnswer()).isFalse();
        assertThat(문답("   ").hasAnswer()).isFalse();
    }

    @Test
    @DisplayName("건너뛴 문항에 뒤늦게 온 답을 채운다")
    void completeAnswer() {
        ProjectInterviewAnswer answer = 문답(null);

        answer.completeAnswer("뒤늦은 답");

        assertThat(answer.getAnswerText()).isEqualTo("뒤늦은 답");
        assertThat(answer.hasAnswer()).isTrue();
    }

    @Test
    @DisplayName("이미 답이 있으면 완성할 수 없다 - append 는 덮어쓰지 않는다")
    void completeAnswer_이미_답_있음() {
        assertThatThrownBy(() -> 문답("원래 답").completeAnswer("새 답"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("빈 값으로는 완성할 수 없다 - 미완성 상태가 남으면 메서드 이름이 거짓말이 된다")
    void completeAnswer_빈_값() {
        assertThatThrownBy(() -> 문답(null).completeAnswer(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> 문답(null).completeAnswer("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
