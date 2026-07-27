package com.ssafy.secome.member.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
        name = "member",
        uniqueConstraints = @UniqueConstraint(name = "uk_member_provider_oauth_id", columnNames = {"provider", "oauth_id"})
)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String provider;

    @Column(name = "oauth_id", nullable = false, length = 100)
    private String oauthId;

    @Column(length = 255)
    private String email;

    @Column(length = 100)
    private String name;

    @Column(name = "profile_image_url", length = 500)
    private String profileImageUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private Member(String provider, String oauthId, String email, String name, String profileImageUrl) {
        this.provider = provider;
        this.oauthId = oauthId;
        this.email = email;
        this.name = name;
        this.profileImageUrl = profileImageUrl;
    }

    public static Member register(String provider, String oauthId, String email, String name, String profileImageUrl) {
        return new Member(provider, oauthId, email, name, profileImageUrl);
    }

    /**
     * 소셜 계정에서 다시 받아온 프로필로 갱신한다.
     * 구글 프로필 이미지 URL 은 영구 주소가 아니라서, 로그인할 때마다 최신 값으로 덮어야 이미지가 깨지지 않는다.
     * 받아온 값이 없으면(null) 기존 값을 지우지 않는다 — 일시적인 응답 누락으로 데이터가 사라지면 안 된다.
     */
    public void updateProfile(String name, String profileImageUrl) {
        if (name != null) {
            this.name = name;
        }
        if (profileImageUrl != null) {
            this.profileImageUrl = profileImageUrl;
        }
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
