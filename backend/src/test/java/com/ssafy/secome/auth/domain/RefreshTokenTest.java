package com.ssafy.secome.auth.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RefreshTokenTest {

    @Test
    @DisplayName("발급한 원문과는 일치하고 다른 값과는 불일치한다")
    void 발급_후_대조() {
        RefreshToken token = RefreshToken.issue(1L, "raw-token", futureExpiry());

        assertThat(token.matches("raw-token")).isTrue();
        assertThat(token.matches("other-token")).isFalse();
    }

    @Test
    @DisplayName("회전하면 옛 원문은 불일치, 새 원문은 일치한다")
    void 회전_후_대조() {
        RefreshToken token = RefreshToken.issue(1L, "old-raw", futureExpiry());

        token.rotate("new-raw", futureExpiry());

        assertThat(token.matches("old-raw")).isFalse();
        assertThat(token.matches("new-raw")).isTrue();
    }

    private Instant futureExpiry() {
        return Instant.now().plus(14, ChronoUnit.DAYS);
    }
}
