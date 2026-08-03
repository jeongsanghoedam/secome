package com.ssafy.secome.document.application;

import com.ssafy.secome.ai.application.DocumentRevisionAiService;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentRepository;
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
    private final DocumentRepository documentRepository;
    private final MeetingMinutesService meetingMinutesService;
    private final DocumentRevisionAiService documentRevisionAiService;

    @Async("documentRevisionExecutor")
    public void process(Long suggestionId) {
        DocumentRevisionSuggestion suggestion = suggestionRepository.findById(suggestionId)
                .orElseThrow(() -> new IllegalStateException("suggestion not found: " + suggestionId));

        suggestion.markProcessing();
        suggestionRepository.save(suggestion);

        // 워커 스레드의 예외는 호출자에게 전파되지 않는다 — 여기서 못 잡으면 PROCESSING으로 영원히 남는다
        try {
            Document document = documentRepository.findById(suggestion.getDocumentId())
                    .orElseThrow(() -> new DocumentNotFoundException(suggestion.getDocumentId()));
            String meetingNote = meetingMinutesService
                    .getMinutes(suggestion.getMeetingId(), suggestion.getRequesterId())
                    .content();

            String revised = documentRevisionAiService.reviseDocument(
                    document.getTitle(), suggestion.getOriginalContent(), meetingNote);

            suggestion.complete(revised);
        } catch (Exception e) {
            suggestion.fail(e.getMessage());
        }
        suggestionRepository.save(suggestion);
    }
}
