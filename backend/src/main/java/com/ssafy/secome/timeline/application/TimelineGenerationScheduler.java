package com.ssafy.secome.timeline.application;

import com.ssafy.secome.notification.application.SendPushCommand;
import com.ssafy.secome.notification.application.SendPushService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectReader;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;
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
    private final ProjectMembershipReader projectMembershipReader;
    private final TimelineGenerationService timelineGenerationService;
    private final SendPushService sendPushService;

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
                Optional<TimelineEntryResult> entry =
                        timelineGenerationService.generate(projectId, period, now);
                if (entry.isPresent()) {
                    created++;
                    notify(projectId, entry.get());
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

    /**
     * 만들었으면 프로젝트 멤버에게 알린다.
     *
     * <p><b>본문에 요약 숫자를 넣는다.</b> 연혁을 열지 않아도 지난 주가 전달되게 하는 것이 이 알림의
     * 목적이다 — 문서는 열어야 읽히지만 알림은 열지 않아도 읽힌다.
     *
     * <p>발송 실패가 생성을 되돌리지 않는다. 항목은 이미 저장됐고 화면에서 볼 수 있으니, 알림이 못
     * 간 것 때문에 그 주를 통째로 실패로 만들 이유가 없다.
     */
    private void notify(Long projectId, TimelineEntryResult entry) {
        try {
            List<Long> memberIds = projectMembershipReader.memberIds(projectId);
            if (memberIds.isEmpty()) {
                return;
            }
            sendPushService.send(new SendPushCommand(
                    memberIds,
                    "지난주 타임라인이 정리됐어요",
                    body(entry),
                    "/projects/" + projectId + "/timeline?week=" + entry.periodStart()));
        } catch (RuntimeException e) {
            log.warn("연혁 알림 발송 실패 — project={} period={}", projectId, entry.periodStart(), e);
        }
    }

    /** {@code 반품 30일 확대 · 결정 8 · 문서 4 · 미결 4}. 0 인 항목은 뺀다 — 화면의 숫자 줄과 같은 규칙이다. */
    private static String body(TimelineEntryResult entry) {
        StringJoiner counts = new StringJoiner(" · ");
        appendCount(counts, "결정", entry.decisionCount());
        appendCount(counts, "문서", entry.appliedRevisionCount());
        appendCount(counts, "미결", entry.openIssueCount());
        appendCount(counts, "해결", entry.resolvedCount());
        appendCount(counts, "회의", entry.meetingCount());
        return counts.length() == 0 ? entry.headline() : entry.headline() + " · " + counts;
    }

    private static void appendCount(StringJoiner joiner, String label, int count) {
        if (count > 0) {
            joiner.add(label + " " + count);
        }
    }
}
