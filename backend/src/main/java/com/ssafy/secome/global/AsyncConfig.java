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
}
