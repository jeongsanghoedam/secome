package com.ssafy.secome.notification.domain;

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

/**
 * 브라우저 하나의 Web Push 구독. PushManager.subscribe() 결과를 그대로 저장한다.
 * endpoint 는 push 서비스가 발급하는 고유 URL 이라 여기서 유니크로 잡는다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "push_subscription")
public class PushSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(nullable = false, unique = true, length = 1024)
    private String endpoint;

    // 브라우저 공개키(base64url). 페이로드 암호화에 쓰인다.
    @Column(name = "p256dh", nullable = false)
    private String p256dh;

    // 인증 시크릿(base64url).
    @Column(nullable = false)
    private String auth;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private PushSubscription(Long memberId, String endpoint, String p256dh, String auth) {
        this.memberId = memberId;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
    }

    public static PushSubscription register(Long memberId, String endpoint, String p256dh, String auth) {
        if (memberId == null) {
            throw new IllegalArgumentException("회원 ID는 필수입니다.");
        }
        if (isBlank(endpoint) || isBlank(p256dh) || isBlank(auth)) {
            throw new IllegalArgumentException("구독 정보(endpoint, p256dh, auth)는 필수입니다.");
        }
        return new PushSubscription(memberId, endpoint, p256dh, auth);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
