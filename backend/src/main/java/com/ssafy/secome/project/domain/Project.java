package com.ssafy.secome.project.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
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

    // unique = true: 마이그레이션의 UNIQUE 제약을 테스트 스키마(create-drop)에도 반영한다.
    // 테스트는 Flyway 없이 이 애노테이션만으로 스키마를 만들기 때문.
    @Column(name = "invite_code", length = 8, unique = true)
    private String inviteCode;

    // 저장소의 objectKey. 공개 주소가 아니다 — 주소를 만드는 일은 조회하는 쪽이 한다.
    // null 은 "대표 이미지 미설정"이고, 폴백 이미지는 프론트가 처리한다.
    @Column(name = "image_key", length = 255)
    private String imageKey;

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

    // setter 대신 의도가 드러나는 이름의 변경 메서드를 둔다 (AGENTS.md 규칙 4).
    // create()와 같은 이름 검증을 그대로 적용해 "이름이 비어 있는 프로젝트"가
    // 생성 경로든 수정 경로든 존재할 수 없게 만든다.
    // description은 null이면 "안 건드림"으로 취급한다 — PATCH 요청에 description을
    // 아예 안 보내거나 null로 보냈다고 기존 값이 지워지면 안 되기 때문. 명시적으로
    // 비우고 싶으면 빈 문자열("")을 보내야 한다.
    public void update(String projectName, String description) {
        if (projectName == null || projectName.isBlank()) {
            throw new IllegalArgumentException("프로젝트 이름은 비어 있을 수 없습니다.");
        }
        this.projectName = projectName;
        if (description != null) {
            this.description = description;
        }
    }

    // 리더가 초대 코드를 (재)발급할 때 호출한다. 이미 코드가 있어도 그대로
    // 덮어써 기존 코드를 즉시 무효화한다 — 코드 생성/충돌 확인은 호출하는
    // 서비스의 책임이고, 여기서는 "빈 코드는 발급될 수 없다"만 지킨다.
    public void issueInviteCode(String inviteCode) {
        if (inviteCode == null || inviteCode.isBlank()) {
            throw new IllegalArgumentException("초대 코드는 비어 있을 수 없습니다.");
        }
        this.inviteCode = inviteCode;
    }

    // 대표 이미지를 새 파일로 바꾼다. 옛 파일을 지우는 것은 부르는 쪽의 일이라, 여기서는
    // 바꾸기 전 키를 알 수 있게 두는 것으로 끝낸다(getImageKey).
    //
    // 항상 새 키여야 한다. 저장된 파일에 무기한 캐시 헤더가 붙어 있어서, 같은 키에 덮어쓰면
    // 브라우저가 낡은 이미지를 계속 보여준다(ADR 0016).
    public void changeImage(String imageKey) {
        if (imageKey == null || imageKey.isBlank()) {
            throw new IllegalArgumentException("이미지 키는 비어 있을 수 없습니다.");
        }
        this.imageKey = imageKey;
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
