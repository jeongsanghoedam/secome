package com.ssafy.secome.minutes.application;

import com.ssafy.secome.ai.application.SectionSummaryData;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 버리는 코드. STT를 세션별로 저장하는 실제 구현체가 없으면
 * MeetingMinutesGenerationService(@Service)의 주입 대상이 없어 스프링 컨텍스트가
 * 부팅되지 않는다. 부팅과 dev 수동 테스트를 위해 임시로 빈 목록을 반환한다.
 *
 * STT 저장 도메인의 실 구현체(@Component)가 병합되면 같은 타입 빈이 둘이 되어 시작
 * 시 충돌하므로, 그 시점에 이 클래스를 반드시 삭제하고 실 구현체로 대체한다
 * (스텁 삭제를 강제하는 장치 — StubTeamMembershipReader와 같은 패턴).
 */
// ponytail: throwaway stub so the context boots before STT storage lands. Delete on merge.
@Component
public class StubSessionTranscriptReader implements SessionTranscriptReader {

    @Override
    public List<SectionSummaryData> readByMeetingId(Long meetingId) {
        return List.of();
    }
}
