package com.ssafy.secome.document.domain;

import java.util.Map;

/**
 * AI 초안의 제목으로 문서 카테고리를 고른다.
 *
 * <p>키는 AI 서류 카탈로그의 표준 표기다. AI 서버가 응답 전에 제목을 표준 표기로 정규화하므로
 * (ai/documents/catalog.py 의 {@code resolve_title}) 정확 일치로 찾으면 된다 — 띄어쓰기나
 * 중점이 다른 변형은 이쪽까지 오지 않는다.
 *
 * <p>맵을 {@link DocumentCategory} 안에 두지 않은 것은, 이 표가 AI 카탈로그를 따라 늘어나는
 * 반면 enum 은 문서 목록 필터 등 훨씬 넓게 쓰이기 때문이다.
 *
 * <p>불변 조건 둘:
 * <ul>
 *   <li>모르는 제목은 {@link DocumentCategory#OTHER} — 사용자가 직접 입력한 제목이 여기로 온다.
 *   <li>{@link DocumentCategory#MEETING_NOTE} 는 어떤 초안에도 배정하지 않는다. 회의 후 문서 갱신
 *       플로우가 이 카테고리를 "갱신 근거·갱신 제외" 판정에 쓴다(ai/rag/queries.py).
 * </ul>
 */
public final class DraftCategoryMapper {

    // 카탈로그 14종 중 여기 없는 넷(테스트 계획서·코딩 컨벤션 문서·배포 및 운영 가이드·
    // 보안·개인정보 처리 계획서)은 기본값 OTHER 로 떨어진다. 적어도 결과가 같아 적지 않았다.
    private static final Map<String, DocumentCategory> CATEGORY_BY_TITLE = Map.of(
            "프로젝트 기획서", DocumentCategory.PLANNING,
            "사용자 스토리 정의서", DocumentCategory.PLANNING,
            "개발 일정 및 역할 분담표", DocumentCategory.PLANNING,
            "위험 관리 계획서", DocumentCategory.PLANNING,
            "요구사항 명세서", DocumentCategory.SPECIFICATION,
            "기능 명세서", DocumentCategory.SPECIFICATION,
            "UX/UI 설계서", DocumentCategory.SPECIFICATION,
            "시스템 아키텍처 설계서", DocumentCategory.SPECIFICATION,
            "API 명세서", DocumentCategory.SPECIFICATION,
            "데이터베이스 설계서(ERD)", DocumentCategory.SPECIFICATION);

    private DraftCategoryMapper() {
    }

    public static DocumentCategory from(String title) {
        // Map.of() 가 만드는 맵은 null 키를 조회하면 NPE 를 던진다. 빈 제목은 AI 응답 검증에서
        // 이미 걸러지지만, 그 보증이 다른 클래스에 있어 여기서 터지면 원인을 찾기 어렵다.
        if (title == null) {
            return DocumentCategory.OTHER;
        }
        return CATEGORY_BY_TITLE.getOrDefault(title, DocumentCategory.OTHER);
    }
}
