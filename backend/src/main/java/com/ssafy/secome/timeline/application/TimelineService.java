package com.ssafy.secome.timeline.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.application.ProjectReader;
import com.ssafy.secome.timeline.domain.TimelineEntryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로젝트 연혁을 읽는다. 다른 도메인은 Reader 로만 본다 (ADR 0019).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TimelineService {

    private final ProjectReader projectReader;
    private final ProjectMembershipReader projectMembershipReader;
    private final TimelineEntryRepository timelineEntryRepository;

    /**
     * 한 프로젝트의 연혁 전체를 최신 구간부터. 멤버가 아니면 항목이 있는지조차 알려주지 않는다.
     *
     * <p>구간 수에 상한을 두지 않는다 — 연혁은 세로로 훑는 화면이라 페이지를 나누면 오히려
     * 스크롤이 끊긴다. 프로젝트 하나가 몇 십 주라 한 번에 보내도 작다.
     */
    public List<TimelineEntryResult> getTimeline(Long projectId, Long memberId) {
        if (!projectReader.exists(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }

        return timelineEntryRepository.findByProjectIdOrderByPeriodStartDesc(projectId).stream()
                .map(TimelineEntryResult::from)
                .toList();
    }
}
