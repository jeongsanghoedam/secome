package com.ssafy.secome.timeline.application;

import com.ssafy.secome.timeline.domain.TimelineRegenerationJob;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJobRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 큐에 든 재생성 잡 하나를 실제로 돈다.
 *
 * <p><b>잡 서비스와 별도 빈이다.</b> 같은 클래스 안에서 부르면 프록시를 건너뛰어 {@code @Async} 가
 * 안 먹는다(self-invocation) — {@code DocumentRevisionProcessor} 와 같은 이유다.
 *
 * <p><b>{@code @Transactional} 을 걸지 않는다.</b> AI 호출이 20초~2분인데 그 시간 내내 커넥션을
 * 물고 있을 이유가 없다. 상태 갱신(save)만 각각 짧은 기본 트랜잭션으로 나간다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimelineRegenerationProcessor {

    private final TimelineRegenerationJobRepository jobRepository;
    private final TimelineGenerationService timelineGenerationService;

    @Async("timelineRegenerationExecutor")
    public void process(Long jobId) {
        TimelineRegenerationJob job = jobRepository.findById(jobId).orElse(null);
        if (job == null) {
            // 큐에 넣은 직후라 없을 수 없다. 있었다면 커밋 전에 넘긴 것이므로 조용히 넘기지 않는다.
            log.error("재생성 잡을 찾지 못했다 — jobId={}", jobId);
            return;
        }

        job.markProcessing();
        jobRepository.save(job);

        // 워커 스레드의 예외는 호출자에게 전파되지 않는다. 여기서 못 잡으면 잡이 PROCESSING 으로
        // 영원히 남고, 그러면 같은 구간의 다음 요청도 "이미 도는 중" 으로 막힌다.
        try {
            timelineGenerationService.regenerate(
                    job.getProjectId(), job.period(), job.getRequesterId(), Instant.now());
            job.complete();
        } catch (Exception e) {
            log.warn("연혁 재생성 실패 — project={} period={}", job.getProjectId(), job.getPeriodStart(), e);
            job.fail(e.getMessage());
        }
        jobRepository.save(job);
    }
}
