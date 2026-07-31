package com.ssafy.secome.meeting.domain;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SessionUtteranceRepository extends JpaRepository<SessionUtterance, Long> {

    /**
     * 다시 변환하기 전에 이전 시도의 결과를 지운다. 이것이 없으면 재시도가 성공했을 때 같은
     * 대화가 두 벌 쌓인다.
     */
    void deleteByTranscriptionId(Long transcriptionId);
}
