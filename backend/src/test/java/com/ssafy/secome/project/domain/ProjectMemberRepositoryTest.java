package com.ssafy.secome.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class ProjectMemberRepositoryTest {

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Test
    @DisplayName("저장된 project_id, member_id 조합이면 true")
    void 존재하는_팀원() {
        projectMemberRepository.saveAndFlush(ProjectMember.leader(1L, 10L));

        assertThat(projectMemberRepository.existsByProjectIdAndMemberId(1L, 10L)).isTrue();
    }

    @Test
    @DisplayName("저장되지 않은 조합이면 false")
    void 존재하지_않는_팀원() {
        assertThat(projectMemberRepository.existsByProjectIdAndMemberId(1L, 999L)).isFalse();
    }

    @Test
    @DisplayName("내가 속한 모든 프로젝트 멤버십을 반환한다")
    void 내_멤버십_전체_조회() {
        projectMemberRepository.saveAndFlush(ProjectMember.leader(1L, 10L));
        projectMemberRepository.saveAndFlush(ProjectMember.leader(2L, 10L));
        projectMemberRepository.saveAndFlush(ProjectMember.leader(3L, 999L)); // 다른 사람의 멤버십

        List<ProjectMember> result = projectMemberRepository.findByMemberId(10L);

        assertThat(result).extracting(ProjectMember::getProjectId)
                .containsExactlyInAnyOrder(1L, 2L);
    }

    @Test
    @DisplayName("속한 프로젝트가 없으면 빈 목록을 반환한다")
    void 소속_없음() {
        List<ProjectMember> result = projectMemberRepository.findByMemberId(999L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("프로젝트의 멤버 수를 센다")
    void 멤버_수_카운트() {
        projectMemberRepository.saveAndFlush(ProjectMember.leader(1L, 10L));
        projectMemberRepository.saveAndFlush(ProjectMember.leader(1L, 20L));
        projectMemberRepository.saveAndFlush(ProjectMember.leader(2L, 30L)); // 다른 프로젝트

        assertThat(projectMemberRepository.countByProjectId(1L)).isEqualTo(2);
    }

    @Test
    @DisplayName("멤버가 없는 프로젝트는 0을 반환한다")
    void 멤버_수_없음() {
        assertThat(projectMemberRepository.countByProjectId(999L)).isEqualTo(0);
    }

    @Test
    @DisplayName("프로젝트의 멤버를 가입순으로 반환하고, 다른 프로젝트는 섞이지 않는다")
    void 멤버_목록_가입순() {
        projectMemberRepository.saveAndFlush(ProjectMember.leader(1L, 10L));
        projectMemberRepository.saveAndFlush(ProjectMember.member(1L, 20L));
        projectMemberRepository.saveAndFlush(ProjectMember.member(2L, 30L)); // 다른 프로젝트

        List<ProjectMember> result = projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(1L);

        assertThat(result)
                .extracting(ProjectMember::getMemberId, ProjectMember::getRole)
                .containsExactly(
                        tuple(10L, ProjectRole.LEADER),
                        tuple(20L, ProjectRole.MEMBER)
                );
    }
}
