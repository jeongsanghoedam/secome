package com.ssafy.secome.minutes.application;

import com.ssafy.secome.ai.application.SectionSummaryData;
import java.util.List;

// minutes가 STT에서 읽는 것을 담는 경계 계약. 세션별로 이미 화자 구분 없이 저장된 STT
// 텍스트를 (세션 제목, 텍스트) 목록으로 돌려준다. 구현체는 STT를 저장하는 도메인에서
// @Component로 제공한다.
public interface SessionTranscriptReader {

    List<SectionSummaryData> readByMeetingId(Long meetingId);
}
