package com.ssafy.secome.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class RefreshTokenRepositoryTest {

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("member_id 로 저장된 refresh 를 조회한다")
    void 회원별_조회() {
        refreshTokenRepository.saveAndFlush(RefreshToken.issue(10L, "raw-token", futureExpiry()));

        assertThat(refreshTokenRepository.findByMemberId(10L)).isPresent();
    }

    @Test
    @DisplayName("저장된 적 없는 member_id 는 빈 값")
    void 회원별_조회_없음() {
        assertThat(refreshTokenRepository.findByMemberId(999L)).isEmpty();
    }

    @Test
    @DisplayName("member_id 로 삭제한다")
    void 회원별_삭제() {
        refreshTokenRepository.saveAndFlush(RefreshToken.issue(10L, "raw-token", futureExpiry()));

        refreshTokenRepository.deleteByMemberId(10L);

        assertThat(refreshTokenRepository.findByMemberId(10L)).isEmpty();
    }

    private Instant futureExpiry() {
        return Instant.now().plus(14, ChronoUnit.DAYS);
    }
}
