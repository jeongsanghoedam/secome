package com.ssafy.secome.document.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DraftCategoryMapperTest {

    // ai/documents/catalog.py 의 DOCUMENT_TEMPLATE_CATALOG 전 14종. 표기가 한 글자라도 어긋나면
    // 매핑이 조용히 OTHER 로 떨어지므로 카탈로그를 그대로 옮겨 적어 고정한다.
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "프로젝트 기획서, PLANNING",
            "사용자 스토리 정의서, PLANNING",
            "개발 일정 및 역할 분담표, PLANNING",
            "위험 관리 계획서, PLANNING",
            "요구사항 명세서, SPECIFICATION",
            "기능 명세서, SPECIFICATION",
            "UX/UI 설계서, SPECIFICATION",
            "시스템 아키텍처 설계서, SPECIFICATION",
            "API 명세서, SPECIFICATION",
            "데이터베이스 설계서(ERD), SPECIFICATION",
            "테스트 계획서, OTHER",
            "코딩 컨벤션 문서, OTHER",
            "배포 및 운영 가이드, OTHER",
            "보안·개인정보 처리 계획서, OTHER",
    })
    @DisplayName("카탈로그 14종은 정해진 카테고리로 간다")
    void 카탈로그_전수(String title, DocumentCategory expected) {
        assertThat(DraftCategoryMapper.from(title)).isEqualTo(expected);
    }

    // 사용자가 직접 입력한 제목이 이 경로로 온다. "사전 회의록" 은 이번 플로우에서 제외한
    // 서류라 맵에 없고, 따라서 다른 미지 제목과 같이 OTHER 다.
    @ParameterizedTest
    @ValueSource(strings = {"우리 팀 온보딩 문서", "사전 회의록", "프로젝트기획서", "", "   "})
    @DisplayName("맵에 없는 제목은 OTHER 다")
    void 미지_제목_OTHER(String title) {
        assertThat(DraftCategoryMapper.from(title)).isEqualTo(DocumentCategory.OTHER);
    }

    @Test
    @DisplayName("제목이 null 이어도 NPE 없이 OTHER 다")
    void null_제목_OTHER() {
        assertThat(DraftCategoryMapper.from(null)).isEqualTo(DocumentCategory.OTHER);
    }

    // 회의 후 문서 갱신 플로우가 MEETING_NOTE 를 "갱신 근거·갱신 제외" 판정에 쓴다
    // (ai/rag/queries.py). 초안이 이 카테고리를 달면 그 판정이 오염된다.
    @Test
    @DisplayName("어떤 제목도 MEETING_NOTE 로 가지 않는다")
    void MEETING_NOTE_금지() {
        List<String> catalog = List.of(
                "프로젝트 기획서", "요구사항 명세서", "기능 명세서", "사용자 스토리 정의서",
                "UX/UI 설계서", "시스템 아키텍처 설계서", "API 명세서", "데이터베이스 설계서(ERD)",
                "테스트 계획서", "개발 일정 및 역할 분담표", "코딩 컨벤션 문서",
                "배포 및 운영 가이드", "보안·개인정보 처리 계획서", "위험 관리 계획서",
                "사전 회의록", "회의록", "아무 제목");

        assertThat(catalog).extracting(DraftCategoryMapper::from)
                .doesNotContain(DocumentCategory.MEETING_NOTE);
    }
}
