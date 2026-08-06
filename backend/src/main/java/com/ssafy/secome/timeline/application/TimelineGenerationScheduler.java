package com.ssafy.secome.timeline.application;

import com.ssafy.secome.project.application.ProjectReader;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매주 월요일 아침, 프로젝트마다 <b>지난 구간</b>의 요약과 다음 두 구간의 제안을 만든다.
 * 사용자가 요청하지 않아도 만들어진다 (spec/project-timeline.md "생성과 재생성").
 *
 * <p><b>프로젝트를 하나씩 순서대로 돈다.</b> AI 서버가 이 엔드포인트의 동시 실행을 3으로 막고
 * 있고(ai/projects/service.py) 한 건이 20초~2분이라, 한꺼번에 밀어넣어도 저쪽에서 줄을 설 뿐이다.
 * 순서대로 도는 편이 무엇이 어디까지 됐는지 로그로 읽힌다.
 *
 * <p><b>{@code @Transactional} 을 붙이지 않는다.</b> 배치 전체가 프로젝트 수 × 최대 2분이라
 * 트랜잭션으로 묶으면 커넥션 하나가 그 시간 내내 묶인다. 저장 경계는
 * {@link TimelineGenerationService} 안의 {@code saveAll} 하나다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TimelineGenerationScheduler {

    private final ProjectReader projectReader;
    private final TimelineGenerationService timelineGenerationService;

    /**
     * 월요일 08:00 (한국 시각). 구간이 월요일 00:00 에 갈리므로, 그 뒤여야 직전 구간이 닫혀 있다.
     *
     * <p>{@code zone} 을 빼면 서버 기본 시간대로 돈다 — 구간을 KST 로 가르면서 배치는 UTC 로 도는
     * 조합이 되면, 월요일 아침에 도는 것처럼 보이는 실행이 실제로는 일요일에 일어난다.
     */
    @Scheduled(cron = "0 0 8 * * MON", zone = "Asia/Seoul")
    public void run() {
        Instant now = Instant.now();
        TimelinePeriod period = TimelinePeriod.containing(now).previous();

        int created = 0;
        int skipped = 0;
        int failed = 0;
        for (Long projectId : projectReader.allIds()) {
            // 프로젝트 하나의 실패가 뒤쪽 프로젝트를 끌고 가지 않게 여기서 끊는다. AI 서버 장애나
            // 깨진 회의록 하나로 그 주 배치 전체가 날아가면, 다시 도는 것은 다음 주 월요일이다.
            try {
                if (timelineGenerationService.generate(projectId, period, now)) {
                    created++;
                } else {
                    skipped++;
                }
            } catch (RuntimeException e) {
                failed++;
                log.error("연혁 주간 생성 실패 — project={} period={}", projectId, period.start(), e);
            }
        }

        log.info("연혁 주간 생성 완료 — period={} 생성={} 건너뜀={} 실패={}",
                period.start(), created, skipped, failed);
    }
}
