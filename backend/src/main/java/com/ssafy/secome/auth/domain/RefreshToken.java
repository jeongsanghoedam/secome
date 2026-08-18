package com.ssafy.secome.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * refresh 원문은 저장하지 않는다 — DB 유출이 곧 14일 세션 유출이라 SHA-256 해시만 둔다.
 * exp 판정은 JwtProvider(서명 파싱)가 1차로 하므로, expiresAt 은 회전/정리를 위한 기록일 뿐이다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "refresh_token",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_refresh_token_member_id", columnNames = "member_id"))
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private RefreshToken(Long memberId, String rawToken, Instant expiresAt) {
        this.memberId = memberId;
        this.tokenHash = hash(rawToken);
        this.expiresAt = expiresAt;
    }

    public static RefreshToken issue(Long memberId, String rawToken, Instant expiresAt) {
        return new RefreshToken(memberId, rawToken, expiresAt);
    }

    /** setter 아님 — 회전은 "해시와 만료를 새 값으로 교체한다"는 한 가지 의도. */
    public void rotate(String rawToken, Instant expiresAt) {
        this.tokenHash = hash(rawToken);
        this.expiresAt = expiresAt;
    }

    public boolean matches(String rawToken) {
        return this.tokenHash.equals(hash(rawToken));
    }

    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 미지원 JVM", e);
        }
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
