package com.ssafy.secome.auth.presentation;

import com.ssafy.secome.auth.application.LogoutService;
import com.ssafy.secome.auth.application.RefreshTokenMissingException;
import com.ssafy.secome.auth.application.TokenReissueResult;
import com.ssafy.secome.auth.application.TokenReissueService;
import com.ssafy.secome.auth.infrastructure.RefreshTokenCookie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final TokenReissueService tokenReissueService;
    private final LogoutService logoutService;
    private final RefreshTokenCookie refreshTokenCookie;

    @PostMapping("/reissue")
    public ResponseEntity<TokenReissueResponse> reissue(
            @CookieValue(value = "refreshToken", required = false) String refreshToken
    ) {
        if (refreshToken == null) {
            throw new RefreshTokenMissingException();
        }
        TokenReissueResult result = tokenReissueService.reissue(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.of(result.rotatedRefreshToken()).toString())
                .body(new TokenReissueResponse(result.accessToken(), "Bearer", result.accessExpiresInSeconds()));
    }

    @PostMapping("/logout")
    public ResponseEntity<LogoutResponse> logout(
            @CookieValue(value = "refreshToken", required = false) String refreshToken
    ) {
        if (refreshToken == null) {
            throw new RefreshTokenMissingException();
        }
        logoutService.logout(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.expired().toString())
                .body(new LogoutResponse("로그아웃 되었습니다."));
    }
}
