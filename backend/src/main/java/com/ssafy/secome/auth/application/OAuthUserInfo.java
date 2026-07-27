package com.ssafy.secome.auth.application;

public record OAuthUserInfo(String provider, String oauthId, String email, String name, String profileImageUrl) {
}
