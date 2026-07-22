package com.ssafy.secome.meeting.application;

/**
 * 다른 도메인(project)과의 경계 계약. 구현체는 project 도메인에서 @Component 로 제공한다.
 */
public interface ProjectMembershipReader {

    boolean isMember(Long projectId, Long memberId);
}
