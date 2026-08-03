package com.ssafy.secome.ai.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AiCallQuotaTest {

    @Test
    @DisplayName("DEFAULT 는 분당 10 회, 시간당 30 회다")
    void 기본값() {
        assertThat(AiCallQuota.DEFAULT.perMinute()).isEqualTo(10);
        assertThat(AiCallQuota.DEFAULT.perHour()).isEqualTo(30);
    }

    @Test
    @DisplayName("한도가 0 이하면 IllegalArgumentException")
    void 한도_0이하() {
        assertThatThrownBy(() -> new AiCallQuota(0, 30))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AiCallQuota(10, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("시간 한도가 분 한도보다 작으면 IllegalArgumentException")
    void 시간_한도가_더_작음() {
        assertThatThrownBy(() -> new AiCallQuota(10, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("시간 한도와 분 한도가 같은 것은 허용한다 — 시간당 한 윈도만 쓰는 설정")
    void 두_한도가_같음() {
        assertThat(new AiCallQuota(10, 10).perHour()).isEqualTo(10);
    }
}
