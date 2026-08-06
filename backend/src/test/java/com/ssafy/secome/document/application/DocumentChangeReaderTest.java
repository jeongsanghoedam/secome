package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.global.JpaConfig;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

// JpaConfig 를 같이 들이는 이유: @DataJpaTest 슬라이스는 @EnableJpaAuditing 을 끌어오지 않아
// @CreatedDate 가 비고, 두 테이블 모두 created_at 이 NOT NULL 이라 저장부터 실패한다.
@DataJpaTest
@Import({DocumentChangeReader.class, JpaConfig.class})
class DocumentChangeReaderTest {

    private static final Long PROJECT = 1L;
    private static final Instant FROM = Instant.parse("2026-08-02T15:00:00Z"); // KST 8/3(월) 00:00
    private static final Instant TO = Instant.parse("2026-08-09T15:00:00Z");   // KST 8/10(월) 00:00
    private static final Instant INSIDE = Instant.parse("2026-08-05T01:00:00Z");

    @Autowired
    private DocumentChangeReader documentChangeReader;

    @Autowired
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Autowired
    private DocumentRepository documentRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("적용된 갱신만 센다 — 거절된 제안은 문서를 바꾸지 않았다")
    void 적용된_것만_센다() {
        applied(UUID.randomUUID(), "반영된 문서", INSIDE);
        rejected(UUID.randomUUID(), "거절된 문서", INSIDE);

        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO))
                .extracting(AppliedDocument::title)
                .containsExactly("반영된 문서");
    }

    @Test
    @DisplayName("같은 문서를 여러 번 고쳤어도 한 건이고, 제목은 마지막 것을 쓴다")
    void 같은_문서는_한_건이다() {
        UUID documentId = UUID.randomUUID();
        applied(documentId, "옛 제목", INSIDE);
        applied(documentId, "새 제목", INSIDE.plusSeconds(120));

        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO))
                .containsExactly(new AppliedDocument(documentId, "새 제목"));
    }

    @Test
    @DisplayName("구간의 시작은 포함하고 끝은 포함하지 않는다")
    void 구간은_반개구간이다() {
        applied(UUID.randomUUID(), "시작 경계", FROM);
        applied(UUID.randomUUID(), "끝 경계", TO);

        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO))
                .extracting(AppliedDocument::title)
                .containsExactly("시작 경계");
    }

    @Test
    @DisplayName("다른 프로젝트의 갱신은 섞이지 않는다")
    void 프로젝트로_가른다() {
        applied(PROJECT, UUID.randomUUID(), "내 문서", INSIDE);
        applied(999L, UUID.randomUUID(), "남의 문서", INSIDE);

        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO))
                .extracting(AppliedDocument::title)
                .containsExactly("내 문서");
    }

    @Test
    @DisplayName("구간에 만들어진 문서만 만든 순서로 준다")
    void 구간에_생긴_문서를_준다() {
        createdDocument("구간 안", INSIDE);
        createdDocument("구간 뒤", TO);

        assertThat(documentChangeReader.createdTitles(PROJECT, FROM, TO))
                .containsExactly("구간 안");
    }

    @Test
    @DisplayName("휴지통에 있는 문서는 세지 않는다")
    void 지운_문서는_빠진다() {
        Document document = createdDocument("지운 문서", INSIDE);
        document.delete(LocalDateTime.now());
        documentRepository.saveAndFlush(document);

        assertThat(documentChangeReader.createdTitles(PROJECT, FROM, TO)).isEmpty();
    }

    // --- 만들기 ---------------------------------------------------------------

    private void applied(UUID documentId, String title, Instant at) {
        applied(PROJECT, documentId, title, at);
    }

    private void applied(Long projectId, UUID documentId, String title, Instant at) {
        DocumentRevisionSuggestion suggestion = suggestion(projectId, documentId, title);
        suggestion.complete("고친 본문");
        suggestion.apply();
        backdateSuggestion(suggestionRepository.saveAndFlush(suggestion).getId(), at);
    }

    private void rejected(UUID documentId, String title, Instant at) {
        DocumentRevisionSuggestion suggestion = suggestion(PROJECT, documentId, title);
        suggestion.reject();
        backdateSuggestion(suggestionRepository.saveAndFlush(suggestion).getId(), at);
    }

    private static DocumentRevisionSuggestion suggestion(Long projectId, UUID documentId, String title) {
        return DocumentRevisionSuggestion.create(
                UUID.randomUUID(), projectId, 1L, documentId, title, "원본 본문", 1L);
    }

    private Document createdDocument(String title, Instant at) {
        Document document = documentRepository.saveAndFlush(Document.builder()
                .projectId(PROJECT)
                .category(DocumentCategory.PLANNING)
                .title(title)
                .content("본문")
                .authorId(1L)
                .build());
        backdate("documents", document.getId(), at);
        return documentRepository.findById(document.getId()).orElseThrow();
    }

    private void backdateSuggestion(Long id, Instant at) {
        backdate("document_revision_suggestions", id, at);
    }

    /**
     * {@code created_at} 은 감사(auditing)가 저장 시각으로 채워서 코드로는 못 정한다.
     * 구간 경계를 재려면 그 값을 정확히 놓아야 해서 SQL 로 되돌린다.
     */
    private void backdate(String table, Object id, Instant at) {
        entityManager.getEntityManager()
                .createNativeQuery("UPDATE " + table + " SET created_at = ?1 WHERE id = ?2")
                .setParameter(1, LocalDateTime.ofInstant(at, ZoneOffset.UTC))
                .setParameter(2, id)
                .executeUpdate();
        entityManager.clear();
    }

    @Test
    @DisplayName("아무것도 없으면 빈 목록이다")
    void 없으면_빈_목록() {
        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO)).isEmpty();
        assertThat(documentChangeReader.createdTitles(PROJECT, FROM, TO)).isEmpty();
    }

    @Test
    @DisplayName("처음 반영된 순서로 준다")
    void 반영_순서로_준다() {
        List<UUID> ids = List.of(UUID.randomUUID(), UUID.randomUUID());
        applied(ids.get(1), "나중", INSIDE.plusSeconds(600));
        applied(ids.get(0), "먼저", INSIDE);

        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO))
                .containsExactly(
                        new AppliedDocument(ids.get(0), "먼저"),
                        new AppliedDocument(ids.get(1), "나중"));
    }

    @Test
    @DisplayName("제목만이 아니라 문서 ID 도 준다 — 연혁 카드가 그 문서로 링크를 건다")
    void 문서_ID_도_준다() {
        UUID documentId = UUID.randomUUID();
        applied(documentId, "쇼핑몰 요구사항 명세서", INSIDE);

        assertThat(documentChangeReader.appliedDocuments(PROJECT, FROM, TO))
                .singleElement()
                .extracting(AppliedDocument::id)
                .isEqualTo(documentId);
    }
}
