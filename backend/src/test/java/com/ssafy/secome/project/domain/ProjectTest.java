package com.ssafy.secome.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProjectTest {

    @Test
    @DisplayName("update()는 이름/설명을 바꾼다")
    void 수정_성공() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");

        project.update("새 이름", "새 설명");

        assertThat(project.getProjectName()).isEqualTo("새 이름");
        assertThat(project.getDescription()).isEqualTo("새 설명");
    }

    @Test
    @DisplayName("update()는 description이 null이면 기존 값을 유지한다")
    void 수정_설명_null이면_유지() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");

        project.update("새 이름", null);

        assertThat(project.getDescription()).isEqualTo("기존 설명");
    }

    @Test
    @DisplayName("update()는 이름이 비어 있으면 IllegalArgumentException")
    void 수정_이름_빈값() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");

        assertThatThrownBy(() -> project.update(" ", "새 설명"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
