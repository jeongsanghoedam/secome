package com.ssafy.secome.ai.application;

import com.ssafy.secome.ai.infrastructure.AiServerClient;
import com.ssafy.secome.ai.infrastructure.RevisionDocumentRequest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// document 도메인이 갱신 대상 문서 추천을 요청하는 경계 (MeetingSummaryService와 같은 패턴)
@Service
@RequiredArgsConstructor
public class DocumentRevisionAiService {

    private final AiServerClient aiServerClient;
    private final AiCallLimiter aiCallLimiter;

    // 회의록 + 문서 제목 목록을 보내 고칠 문서 제목만 받아온다.
    // requesterId는 AI 서버로 가지 않는다 — 한도를 세기 위해서만 받는다.
    public List<String> recommendTitlesToRevise(
            String meetingNote, List<String> documentTitles, Long requesterId) {
        aiCallLimiter.requireWithinLimit(requesterId);
        return aiServerClient.revisionDocument(new RevisionDocumentRequest(meetingNote, documentTitles)).titles();
    }
}
