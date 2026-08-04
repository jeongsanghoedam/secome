-- 본문 저장 포맷을 마크다운으로 통일하며(ADR 0017) HTML 로 저장된 기존 본문을 폐기한다.
-- 백필(HTML→마크다운 변환)이 아니라 삭제인 이유: 아직 실데이터가 적은 개발 단계라
-- 변환기를 만들고 검증하는 비용이 데이터의 가치보다 크다. ADR 이 비가역임을 명시한다.
--
-- 삭제 순서는 FK 역순이다. 폴더는 본문이 없어 남긴다.
-- AI 서버의 파생 테이블(document_chunks·minutes_chunks)은 Flyway 밖에 있고,
-- 다음 동기화의 고아 정리(delete_orphan_*)가 지워진 원본을 따라 정리한다.

DELETE FROM document_revision_suggestions;
DELETE FROM meeting_reference_document;
DELETE FROM documents;
DELETE FROM meeting_minutes;
