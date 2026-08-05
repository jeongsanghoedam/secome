package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.domain.AiCallCounter;
import com.ssafy.secome.ai.domain.AiCallQuota;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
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
 * <p><b>한도는 설정에서 온다</b>({@code ai.rate-limit}). 원래는 코드에 박아 두고 "429 가 이렇게
 * 찍혀서 이렇게 바꿨다" 는 커밋으로 남기려 했는데, dev 배포에서는 한도를 사실상 풀어야 해서
 * 뒤집었다. dev 와 prod 는 같은 {@code prod} 프로파일로 뜨므로 프로파일로는 갈릴 수 없고,
 * 남는 수단이 환경 변수다.
 *
 * <p>운영 값을 바꿀 때는 여전히 {@code application.yml} 의 기본값을 커밋으로 고친다. 환경 변수는
 * Jenkins 가 dev 배포에 넣는 {@code .env.dev} 에서만 사용한다. prod 에 변수가 없으면 기본값을
 * 그대로 쓰므로 운영 설정을 별도로 바꾸지 않아도 된다.
 */
@Configuration
public class AiCallCounterConfig {

    /**
     * 값이 잘못되면 {@link AiCallQuota} 생성자가 부팅을 멈춘다 — 0 이하이거나 시간 한도가 분
     * 한도보다 작은 조합이다. 환경 변수 오타를 런타임까지 끌고 가지 않는다.
     */
    @Bean
    AiCallCounter aiCallCounter(
            @Value("${ai.rate-limit.per-minute}") int perMinute,
            @Value("${ai.rate-limit.per-hour}") int perHour) {
        return new AiCallCounter(new AiCallQuota(perMinute, perHour), Clock.systemUTC());
    }
}
