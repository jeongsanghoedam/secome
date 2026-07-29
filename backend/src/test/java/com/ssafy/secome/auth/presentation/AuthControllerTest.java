package com.ssafy.secome.auth.presentation;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.auth.application.LogoutService;
import com.ssafy.secome.auth.application.TokenReissueResult;
import com.ssafy.secome.auth.application.TokenReissueService;
import com.ssafy.secome.auth.infrastructure.RefreshTokenCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.ResponseCookie;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TokenReissueService tokenReissueService;

    @MockitoBean
    private LogoutService logoutService;

    @MockitoBean
    private RefreshTokenCookie refreshTokenCookie;

    @Test
    @DisplayName("refresh 쿠키 없이 호출하면 401 AUTH_002")
    void 쿠키_없음_401() throws Exception {
        mockMvc.perform(post("/auth/reissue"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_002"));
    }

    @Test
    @DisplayName("정상 refresh 면 200 과 회전된 refresh 쿠키를 반환한다")
    void 정상_리이슈_200() throws Exception {
        when(tokenReissueService.reissue("old-raw"))
                .thenReturn(new TokenReissueResult("new-access", "new-raw", 1800L));
        when(refreshTokenCookie.of(anyString())).thenReturn(
                ResponseCookie.from("refreshToken", "new-raw").httpOnly(true).build());

        mockMvc.perform(post("/auth/reissue").cookie(new Cookie("refreshToken", "old-raw")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("new-raw")));
    }

    @Test
    @DisplayName("로그아웃: refresh 쿠키 없이 호출하면 401 AUTH_002")
    void 로그아웃_쿠키_없음_401() throws Exception {
        mockMvc.perform(post("/auth/logout"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_002"));
    }

    @Test
    @DisplayName("로그아웃: 정상이면 200 과 만료 쿠키(Max-Age=0)를 반환한다")
    void 정상_로그아웃_200() throws Exception {
        when(refreshTokenCookie.expired()).thenReturn(
                ResponseCookie.from("refreshToken", "").httpOnly(true).path("/").maxAge(0).build());

        mockMvc.perform(post("/auth/logout").cookie(new Cookie("refreshToken", "raw")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("로그아웃 되었습니다."))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
    }
}
