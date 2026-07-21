package com.ssafy.secome.meeting.application;

/**
 * Team 도메인이 아직 코드로 없어 경계 계약으로만 둔다. 구현체는 Team 도메인에서 @Component 로 제공한다.
 */
public interface TeamMembershipReader {

    boolean isMember(Long teamId, Long memberId);
}
