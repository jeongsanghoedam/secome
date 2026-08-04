package com.ssafy.secome.ai.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

// 운영 수치(10/30)는 application.yml 에 있어서 여기서 고정하지 않는다. 이 클래스가 지키는 것은
// "어떤 수가 오더라도 말이 되는 조합인가" 다 — 환경 변수 오타를 부팅 시점에 잡는 근거다.
class AiCallQuotaTest {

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
