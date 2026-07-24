package com.ssafy.secome.project.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import jakarta.persistence.Table;

import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "project")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_name", nullable = false, length = 150)
    private String projectName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private Project(Long createdBy, String projectName, String description) {
        this.createdBy = createdBy;
        this.projectName = projectName;
        this.description = description;
    }

    public static Project create(Long createdBy, String projectName, String description) {
        if (createdBy == null) {
            throw new IllegalArgumentException("생성자 ID는 필수입니다.");
        }
        if (projectName == null || projectName.isBlank()) {
            throw new IllegalArgumentException("프로젝트 이름은 비어 있을 수 없습니다.");
        }
        return new Project(createdBy, projectName, description);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
