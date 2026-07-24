package com.ssafy.secome.project.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "project_member",
        uniqueConstraints = @UniqueConstraint(name = "uk_project_member_project_id_member_id", columnNames = {"project_id", "member_id"})
)
public class ProjectMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProjectRole role;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    private ProjectMember(Long projectId, Long memberId, ProjectRole role) {
        this.projectId = projectId;
        this.memberId = memberId;
        this.role = role;
    }

    public static ProjectMember leader(Long projectId, Long memberId) {
        return new ProjectMember(projectId, memberId, ProjectRole.LEADER);
    }

    // 리더가 초대해서 합류하는 일반 멤버
    public static ProjectMember member(Long projectId, Long memberId) {
        return new ProjectMember(projectId, memberId, ProjectRole.MEMBER);
    }

    @PrePersist
    void onPersist() {
        this.joinedAt = Instant.now();
    }
}
