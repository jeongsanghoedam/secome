package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.AppliedRevision;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 다른 도메인(timeline)이 기간으로 문서의 변화를 읽는 경계.
 *
 * <p>문서가 바뀐 사실을 알 수 있는 길은 <b>적용된 갱신 제안뿐</b>이다. 손으로 고친 문서는
 * {@code updatedAt} 이 저장할 때마다 덮어써져 무엇이 바뀌었는지 남지 않는다 —
 * {@code backend/docs/spec/project-timeline.md} 의 "보장하지 않는 것" 참고.
 */
@Component
@RequiredArgsConstructor
public class DocumentChangeReader {

    private final DocumentRevisionSuggestionRepository documentRevisionSuggestionRepository;
    private final DocumentRepository documentRepository;

    /**
     * {@code [from, to)} 사이에 <b>만들어진</b> 갱신 중 문서에 반영된 것. 만들어진 순서다.
     *
     * <p>자르는 기준이 적용 시각이 아니라 생성 시각이다 — 근거는
     * {@code DocumentRevisionSuggestionRepository#findAppliedIn} 참고.
     *
     * <p><b>같은 문서를 여러 번 고쳤어도 한 건이다.</b> 한 회의에서 같은 문서에 갱신이 두 번
     * 적용되는 일이 실제로 있는데, 사람이 보기에 그건 "그 문서가 바뀌었다" 하나다.
     * 제목은 그중 마지막 것을 쓴다 — 구간이 끝난 시점의 이름이 화면에 맞다.
     *
     * <p>제목만이 아니라 {@code documentId} 까지 주는 이유는, 연혁 카드가 바뀐 문서로 링크를
     * 걸기 때문이다. ID 는 우리가 아는 값이라 AI 에 물어보지 않는다.
     */
    public List<AppliedDocument> appliedDocuments(Long projectId, Instant from, Instant to) {
        Map<UUID, String> titleByDocument = new LinkedHashMap<>();
        for (AppliedRevision revision :
                documentRevisionSuggestionRepository.findAppliedIn(projectId, utc(from), utc(to))) {
            titleByDocument.put(revision.documentId(), revision.title());
        }
        return titleByDocument.entrySet().stream()
                .map(entry -> new AppliedDocument(entry.getKey(), entry.getValue()))
                .toList();
    }

    /** {@code [from, to)} 사이에 새로 만들어진 문서의 제목. 만든 순서다. */
    public List<String> createdTitles(Long projectId, Instant from, Instant to) {
        return documentRepository.findTitlesCreatedIn(projectId, utc(from), utc(to));
    }

    /**
     * 이 도메인의 시각 컬럼은 타임존 없는 {@code TIMESTAMP} 이고 값은 UTC 다. 그 사실을 아는 곳이
     * 여기라서 환산도 여기서 한다 — 부르는 쪽은 {@code Instant} 만 들고 오면 된다.
     */
    private static LocalDateTime utc(Instant at) {
        return LocalDateTime.ofInstant(at, ZoneOffset.UTC);
    }
}
