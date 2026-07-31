package com.ssafy.secome.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class ProjectRepositoryTest {

    @Autowired
    private ProjectRepository projectRepository;

    @Test
    @DisplayName("저장된 초대 코드면 true")
    void 초대코드_존재() {
        Project project = Project.create(1L, "프로젝트", "설명");
        project.issueInviteCode("AB3D9F2K");
        projectRepository.saveAndFlush(project);

        assertThat(projectRepository.existsByInviteCode("AB3D9F2K")).isTrue();
    }

    @Test
    @DisplayName("저장되지 않은 초대 코드면 false")
    void 초대코드_없음() {
        assertThat(projectRepository.existsByInviteCode("ZZ999999")).isFalse();
    }

    @Test
    @DisplayName("초대 코드로 프로젝트를 찾는다 (합류 경로)")
    void 초대코드로_조회() {
        Project project = Project.create(1L, "프로젝트", "설명");
        project.issueInviteCode("AB3D9F2K");
        projectRepository.saveAndFlush(project);

        assertThat(projectRepository.findByInviteCode("AB3D9F2K"))
                .get()
                .extracting(Project::getProjectName)
                .isEqualTo("프로젝트");
    }

    @Test
    @DisplayName("없는 초대 코드로 찾으면 비어 있다")
    void 초대코드로_조회_없음() {
        assertThat(projectRepository.findByInviteCode("ZZ999999")).isEmpty();
    }

    @Test
    @DisplayName("초대 코드가 없는 프로젝트가 여럿이어도 저장할 수 있다 (NULL은 UNIQUE 제약에서 중복으로 안 침)")
    void 초대코드_미발급_다건_저장() {
        projectRepository.saveAndFlush(Project.create(1L, "프로젝트1", "설명"));

        assertThatCode(() -> projectRepository.saveAndFlush(Project.create(1L, "프로젝트2", "설명")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("같은 초대 코드를 가진 두 프로젝트를 저장하면 UNIQUE 제약 위반")
    void 초대코드_중복_저장_실패() {
        Project first = Project.create(1L, "프로젝트1", "설명");
        first.issueInviteCode("AB3D9F2K");
        projectRepository.saveAndFlush(first);

        Project second = Project.create(1L, "프로젝트2", "설명");
        second.issueInviteCode("AB3D9F2K");

        assertThatThrownBy(() -> projectRepository.saveAndFlush(second))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
