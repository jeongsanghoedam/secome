package com.ssafy.secome.folder.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 문서를 담는 디렉토리. 폴더는 중첩되고, 문서는 폴더를 가리키기만 한다(docs/adr/0012). */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(name = "folders")
// 삭제는 행을 지우지 않고 deleted_at 을 찍는다. Document 와 같은 방식이다.
@SQLRestriction("deleted_at IS NULL")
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

    // 트리에서 폴더 순서를 정하는 값이라 Document 와 같은 방식(Auditing)으로 채운다.
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // null 이면 살아 있는 폴더다. 값이 있으면 휴지통에 있다.
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private Folder(Long projectId, UUID parentId, String name) {
        this.projectId = projectId;
        this.parentId = parentId;
        this.name = name;
    }

    public static Folder create(Long projectId, UUID parentId, String name) {
        return new Folder(projectId, parentId, name);
    }

    /**
     * setter 아님 — 휴지통으로 보낸다. 하위 폴더·문서는 FolderService 가 함께 표시한다.
     * 이미 지워진 폴더는 시각을 덮어쓰지 않는다.
     */
    public void delete(LocalDateTime deletedAt) {
        if (this.deletedAt == null) {
            this.deletedAt = deletedAt;
        }
    }

    /**
     * setter 아님 — 위치만 옮긴다. null 이면 최상위로 올라간다.
     *
     * <p>사이클(자기 자신·자기 하위로 이동) 검사는 하지 않는다. 판단하려면 형제·조상 폴더를 모두 알아야 해서
     * 조회가 필요한데, 엔티티가 리포지토리를 들면 도메인이 DB 를 알게 된다.
     * {@code FolderService.validateNoCycle} 이 이 메서드를 부르기 전에 검사한다.
     */
    public void moveTo(UUID parentId) {
        this.parentId = parentId;
    }

    /**
     * setter 아님 — 이름만 바꾼다. 위치는 그대로다.
     *
     * <p>같은 부모 아래 같은 이름을 막지 않는다. 명세에 제약이 없고 파일 탐색기도 보통 막지 않는다.
     * 형식 검증({@link FolderName})은 요청 DTO 에서 걸러 여기까지 오지 않는다.
     */
    public void rename(String name) {
        this.name = name;
    }
}
