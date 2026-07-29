package com.ssafy.secome.auth.application;

public record TokenReissueResult(
        String accessToken,
        String rotatedRefreshToken,
        long accessExpiresInSeconds
) {
}
