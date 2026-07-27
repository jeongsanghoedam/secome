package com.ssafy.secome.auth.infrastructure;

import com.ssafy.secome.auth.application.OAuthUserInfo;
import java.util.Map;

/**
 * provider마다 제각각인 userinfo 응답 JSON을 우리 형식으로 파싱하는 추상 클래스
 */
abstract class OAuthAttributes {

    protected final Map<String, Object> attributes;

    protected OAuthAttributes(Map<String, Object> attributes) {
        this.attributes = attributes;
    }

    abstract String provider();
    abstract String oauthId();
    abstract String email();
    abstract String name();
    abstract String profileImageUrl();

    final OAuthUserInfo toUserInfo() {
        return new OAuthUserInfo(provider(), oauthId(), email(), name(), profileImageUrl());
    }

    public static OAuthAttributes of(String provider, Map<String, Object> attributes) {
        return switch (provider) {
            case "google" -> new GoogleAttributes(attributes);
            default -> throw new IllegalArgumentException("Unsupported OAuth provider: " + provider);
        };
    }
}
