package com.ssafy.secome.member.application;

/**
 * 소셜 계정으로 회원을 확보할 때 member 컨텍스트가 요구하는 입력.
 */
public record SocialMemberRegisterCommand(
        String provider, String oauthId, String email, String name, String profileImageUrl) {
}
