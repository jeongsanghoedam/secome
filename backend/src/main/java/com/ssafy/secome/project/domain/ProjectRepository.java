package com.ssafy.secome.project.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByInviteCode(String inviteCode);
}
