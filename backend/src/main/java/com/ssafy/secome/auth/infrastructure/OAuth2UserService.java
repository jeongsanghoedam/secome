package com.ssafy.secome.auth.infrastructure;

import com.ssafy.secome.auth.application.MemberOAuthService;
import com.ssafy.secome.auth.application.OAuthUserInfo;
import com.ssafy.secome.member.domain.Member;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OAuth2UserService extends DefaultOAuth2UserService {

    private final MemberOAuthService memberOAuthService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(request);
        String provider = request.getClientRegistration().getRegistrationId();

        Map<String, Object> attributes = oAuth2User.getAttributes();
        OAuthUserInfo userInfo = OAuthAttributes.of(provider, attributes).toUserInfo();

        Member member = memberOAuthService.getOrRegister(userInfo);

        return OAuthPrincipal.of(member.getId(), attributes);
    }
}
