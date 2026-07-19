package com.ssafy.secome.auth.infrastructure;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * 소셜 로그인을 마친 우리 회원. provider 마다 다른 식별자 키(구글 sub, 카카오 id) 대신
 * 우리 memberId 를 principal 이름으로 쓴다.
 */
public class OAuthPrincipal implements OAuth2User {

    private final Long memberId;
    private final Map<String, Object> attributes;

    private OAuthPrincipal(Long memberId, Map<String, Object> attributes) {
        this.memberId = memberId;
        this.attributes = Map.copyOf(attributes);
    }

    public static OAuthPrincipal of(Long memberId, Map<String, Object> attributes) {
        return new OAuthPrincipal(Objects.requireNonNull(memberId), attributes);
    }

    public Long memberId() {
        return memberId;
    }

    /**
     * memberId 와 provider 쪽 식별자가 같은 숫자일 수 있으므로 접두사로 구분한다.
     */
    @Override
    public String getName() {
        return "member:" + memberId;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_MEMBER"));
    }
}
