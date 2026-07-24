package com.ssafy.secome.global;

import com.ssafy.secome.auth.infrastructure.JwtProvider;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// local 프로파일을 명시해서 application-local.yml(.env로 채운 실제 JWT_SECRET)을 쓴다 —
// 서버가 실제로 검증할 수 있는 토큰이어야 하기 때문이다.
// classes = JwtConfig.class 로 좁혀서 BackendApplication 전체(JPA/Security/OAuth2 자동설정)를
// 띄우지 않는다 — 토큰 발급에 JwtProvider 하나만 필요하다.
//
// 목적: 구글 OAuth 로그인 없이 curl/Postman으로 API를 수동 테스트할 때 쓸 accessToken을 만든다.
// /join 은 JWT의 memberId만 보고, Member 테이블 존재 여부는 확인하지 않으므로 임의 id로 충분하다.
@Tag("manual")
@ActiveProfiles("local")
@SpringBootTest(classes = JwtConfig.class)
class TokenMintTest {

    @Autowired
    private JwtProvider jwtProvider;

    @Test
    void 토큰_발급() {
        // 회의 생성 시 호스트/참가자로 쓸 id, 그리고 초대 안 된 사용자 시나리오용 id.
        printToken(1L);
        printToken(2L);
        printToken(999L);
    }

    private void printToken(Long memberId) {
        System.out.println("memberId=" + memberId + " accessToken=" + jwtProvider.createAccessToken(memberId));
    }
}
