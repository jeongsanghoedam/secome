package com.ssafy.secome.timeline.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.timeline.domain.RegenerationStatus;
import com.ssafy.secome.timeline.domain.TimelinePeriod;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJob;
import com.ssafy.secome.timeline.domain.TimelineRegenerationJobRepository;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "이 주를 다시 만들라" 요청을 받아 큐에 넣는다. 만드는 일은 {@link TimelineRegenerationProcessor} 가 한다.
 *
 * <p><b>{@code @Transactional} 을 클래스에 걸지 않는다.</b> 잡 행이 커밋된 <b>뒤에</b> 워커로
 * 넘겨야 한다 — 커밋 전에 넘기면 다른 커넥션에서 도는 워커가 아직 없는 행을 찾는다
 * ({@code DocumentRevisionJobService} 와 같은 이유).
 */
@Service
@RequiredArgsConstructor
public class TimelineRegenerationJobService {

    private final ProjectMembershipReader projectMembershipReader;
    private final TimelineRegenerationJobRepository jobRepository;
    private final TimelineRegenerationProcessor processor;

    /**
     * <b>이미 도는 잡이 있으면 그것을 돌려준다.</b> 부르는 쪽이 원한 것("이 주를 다시 만들라")은
     * 이미 일어나는 중이라 거절할 이유가 없고, 거절하면 부르는 쪽이 그 잡을 따라갈 방법이 없어
     * 진행 상황을 영영 못 본다. 더블클릭도 이 길로 자연스럽게 흡수된다 — gpt-5 는 한 번만 나간다.
     *
     * @param week 구간의 그 주 월요일 ({@code YYYY-MM-DD})
     * @return 폴링에 쓸 잡 ID
     */
    public Long request(Long projectId, String week, Long requesterId) {
        requireMember(projectId, requesterId);
        TimelinePeriod period = toPeriod(week);
        Optional<Long> running = jobRepository
                .findFirstByProjectIdAndPeriodStartAndStatusInOrderByIdDesc(
                        projectId, period.start(), RegenerationStatus.active())
                .map(TimelineRegenerationJob::getId);
        if (running.isPresent()) {
            return running.get();
        }

        TimelineRegenerationJob job =
                jobRepository.save(TimelineRegenerationJob.queue(projectId, period, requesterId));
        // 큐가 넘쳐 워커가 안 받으면 잡 행은 이미 저장돼 있다. 그대로 두면 PENDING 으로 남아
        // 같은 구간의 다음 요청까지 "이미 도는 중" 으로 막는다 — 실패로 닫아야 길이 다시 열린다.
        try {
            processor.process(job.getId());
        } catch (TaskRejectedException e) {
            job.fail("지금은 재생성 요청이 많습니다. 잠시 후 다시 시도해주세요.");
            jobRepository.save(job);
            throw e;
        }
        return job.getId();
    }

    @Transactional(readOnly = true)
    public TimelineRegenerationResult get(Long projectId, Long jobId, Long requesterId) {
        requireMember(projectId, requesterId);
        return jobRepository.findByIdAndProjectId(jobId, projectId)
                .map(TimelineRegenerationResult::from)
                .orElseThrow(() -> new TimelineRegenerationJobNotFoundException(jobId));
    }

    /**
     * 사용자가 준 문자열을 구간으로 바꾼다. 날짜가 아니거나 월요일이 아니면 400 이다 —
     * {@code TimelinePeriod} 가 던지는 {@code IllegalArgumentException} 을 그대로 두면 500 이 나간다.
     */
    private static TimelinePeriod toPeriod(String week) {
        try {
            return new TimelinePeriod(LocalDate.parse(week));
        } catch (DateTimeParseException | IllegalArgumentException e) {
            throw new InvalidTimelinePeriodException(week, e);
        }
    }

    private void requireMember(Long projectId, Long memberId) {
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }
    }
}
