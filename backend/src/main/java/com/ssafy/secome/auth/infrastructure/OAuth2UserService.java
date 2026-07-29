package com.ssafy.secome.auth.infrastructure;

import com.ssafy.secome.auth.application.OAuthUserInfo;
import com.ssafy.secome.member.application.MemberRegistrationService;
import com.ssafy.secome.member.application.SocialMemberRegisterCommand;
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

    private final MemberRegistrationService memberRegistrationService;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User oAuth2User = super.loadUser(request);
        String provider = request.getClientRegistration().getRegistrationId();

        Map<String, Object> attributes = oAuth2User.getAttributes();
        OAuthUserInfo userInfo = OAuthAttributes.of(provider, attributes).toUserInfo();

        Long memberId = memberRegistrationService.getOrRegister(toCommand(userInfo));

        return OAuthPrincipal.of(memberId, attributes);
    }

    /** auth 의 어휘를 member 가 요구하는 형태로 옮긴다. 변환 책임은 호출하는 쪽인 auth 가 진다. */
    private SocialMemberRegisterCommand toCommand(OAuthUserInfo userInfo) {
        return new SocialMemberRegisterCommand(
                userInfo.provider(), userInfo.oauthId(), userInfo.email(), userInfo.name(), userInfo.profileImageUrl());
    }
}
