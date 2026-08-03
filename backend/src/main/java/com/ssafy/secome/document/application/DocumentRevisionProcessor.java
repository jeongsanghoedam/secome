package com.ssafy.secome.document.application;

import com.ssafy.secome.ai.application.DocumentRevisionAiService;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

// 잡 생성 서비스와 별도 빈으로 분리 — 같은 클래스 안에서 부르면 프록시를 건너뛰어 @Async가 안 먹는다
// (self-invocation). @Transactional은 일부러 안 건다 — AI 호출(70~125초) 동안 커넥션을 물지
// 않기 위해, 상태 갱신(save)만 각각 짧은 기본 트랜잭션으로 처리한다.
@Component
@RequiredArgsConstructor
public class DocumentRevisionProcessor {

    private final DocumentRevisionSuggestionRepository suggestionRepository;
    private final MeetingMinutesService meetingMinutesService;
    private final DocumentRevisionAiService documentRevisionAiService;

    @Async("documentRevisionExecutor")
    public void process(Long suggestionId) {
        DocumentRevisionSuggestion suggestion = suggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new IllegalStateException("suggestion not found: " + suggestionId));

        suggestion.markProcessing();
        suggestionRepository.save(suggestion);

        // 워커 스레드의 예외는 호출자에게 전파되지 않는다 — 여기서 못 잡으면 PROCESSING으로 영원히 남는다.
        // 제목·원문이 이미 스냅샷돼 있어 documents를 다시 조회할 필요가 없다 — 그 사이 문서가
        // (소프트) 삭제돼도 이 처리는 영향받지 않는다.
        try {
            String meetingNote = meetingMinutesService
                    .getMinutes(suggestion.getMeetingId(), suggestion.getRequesterId())
                    .content();

            String revised = documentRevisionAiService.reviseDocument(
                    suggestion.getDocumentTitle(), suggestion.getOriginalContent(), meetingNote);

            suggestion.complete(revised);
        } catch (Exception e) {
            suggestion.fail(e.getMessage());
        }
        suggestionRepository.save(suggestion);
    }
}
