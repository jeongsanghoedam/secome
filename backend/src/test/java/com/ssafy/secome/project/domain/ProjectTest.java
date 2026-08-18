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

    @Test
    @DisplayName("issueInviteCode()는 초대 코드를 설정한다")
    void 초대코드_발급_성공() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");

        project.issueInviteCode("AB3D9F2K");

        assertThat(project.getInviteCode()).isEqualTo("AB3D9F2K");
    }

    @Test
    @DisplayName("issueInviteCode()는 재발급 시 기존 코드를 덮어쓴다")
    void 초대코드_재발급_덮어씀() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");
        project.issueInviteCode("AB3D9F2K");

        project.issueInviteCode("XY7Q4H2M");

        assertThat(project.getInviteCode()).isEqualTo("XY7Q4H2M");
    }

    @Test
    @DisplayName("issueInviteCode()는 코드가 비어 있으면 IllegalArgumentException")
    void 초대코드_발급_빈값() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");

        assertThatThrownBy(() -> project.issueInviteCode(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("issueInviteCode()는 코드가 null이면 IllegalArgumentException")
    void 초대코드_발급_null() {
        Project project = Project.create(1L, "기존 이름", "기존 설명");

        assertThatThrownBy(() -> project.issueInviteCode(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
