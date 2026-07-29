package com.ssafy.secome.folder.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 문서를 담는 디렉토리. 폴더는 중첩되고, 문서는 폴더를 가리키기만 한다(docs/adr/0011). */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "folders")
public class Folder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    // 상위 폴더. 최상위 폴더는 null 이다. 연관관계 대신 ID 만 둔다 — 트리는 한 번에 다 읽어서 메모리에서 엮는다.
    @Column(name = "parent_id")
    private UUID parentId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private Folder(Long projectId, UUID parentId, String name) {
        this.projectId = projectId;
        this.parentId = parentId;
        this.name = name;
    }

    public static Folder create(Long projectId, UUID parentId, String name) {
        return new Folder(projectId, parentId, name);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = LocalDateTime.now();
    }
}
