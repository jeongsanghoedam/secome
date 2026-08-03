package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.domain.AiCallCounter;
import com.ssafy.secome.ai.domain.AiCallQuota;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * {@link AiCallCounter} 를 빈으로 세운다.
 *
 * <p>카운터 자신은 Spring 을 모른다 — {@code domain} 이라 애노테이션을 붙이지 않는다(AGENTS.md
 * 규칙 1). 그래서 조립을 여기서 한다. {@code infrastructure} 인 이유는 넣어주는 것이 진짜 시계,
 * 즉 바깥 세계이기 때문이다.
 *
 * <p>시계는 UTC 다. 윈도를 분·시 경계에 맞추는데(truncatedTo) KST 는 UTC 와 정시 차이라 경계가
 * 어긋나지 않고, 로그·지표를 시간대 해석 없이 맞춰 볼 수 있다.
 *
 * <p>한도를 설정 파일로 빼지 않았다. 실사용을 보고 한 번 조정할 값인데, 그 조정은 "429 가 이렇게
 * 찍혀서 이렇게 바꿨다" 는 커밋으로 남는 게 조용한 설정 변경보다 낫다.
 */
@Configuration
public class AiCallCounterConfig {

    @Bean
    AiCallCounter aiCallCounter() {
        return new AiCallCounter(AiCallQuota.DEFAULT, Clock.systemUTC());
    }
}
