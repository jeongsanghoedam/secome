package com.ssafy.secome.global;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class AsyncConfig {

    // core = max = 5: AI 서버가 GMS로 내보내는 동시 호출 상한이 5라(세마포어, ai/docs/API.md 4.4/4.6),
    // 그 이상 스레드를 만들어도 AI 쪽에서 줄만 선다. 여기서 맞춰 두면 백엔드 스레드가 낭비 없이
    // backpressure 역할까지 한다.
    @Bean
    ThreadPoolTaskExecutor documentRevisionExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(5);
        executor.setThreadNamePrefix("doc-revision-");
        executor.initialize();
        return executor;
    }

    // 연혁 재생성. 문서 갱신보다 좁게 잡는다 — AI 서버가 이 엔드포인트만 따로 동시 3으로 막고
    // 있어서(ai/projects/service.py 의 세마포어), 그 이상은 저쪽에서 줄만 선다.
    //
    // 큐를 둔다. 같은 구간의 중복 요청은 잡 서비스가 이미 막아서 한꺼번에 몰릴 수 있는 수가
    // 프로젝트 수를 넘지 않고, 기다리는 동안의 상태(PENDING)가 화면에 그대로 정직하게 보인다.
    // 큐 없이 튕기면 이미 저장된 잡 행이 PENDING 으로 남아 그 구간을 영원히 막는다.
    @Bean
    ThreadPoolTaskExecutor timelineRegenerationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(3);
        executor.setMaxPoolSize(3);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("timeline-regen-");
        executor.initialize();
        return executor;
    }
}
