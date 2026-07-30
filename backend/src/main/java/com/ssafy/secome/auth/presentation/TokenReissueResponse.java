package com.ssafy.secome.auth.presentation;

public record TokenReissueResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {
}
