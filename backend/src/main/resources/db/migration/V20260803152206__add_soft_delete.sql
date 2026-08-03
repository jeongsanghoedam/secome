-- 문서·폴더 삭제를 되돌릴 수 있게 한다. 행을 지우지 않고 deleted_at 을 찍는다.
-- 설계 근거는 docs/superpowers/specs/2026-08-03-soft-delete-design.md 참고.

ALTER TABLE folders   ADD COLUMN deleted_at TIMESTAMP;
ALTER TABLE documents ADD COLUMN deleted_at TIMESTAMP;

-- 모든 조회가 deleted_at IS NULL 로 걸리므로 살아 있는 행만 인덱스에 담는다.
-- 휴지통이 쌓여도 조회 비용이 늘지 않는다.
CREATE INDEX idx_folders_project_alive   ON folders (project_id)   WHERE deleted_at IS NULL;
CREATE INDEX idx_documents_project_alive ON documents (project_id) WHERE deleted_at IS NULL;

-- 기존 FK 의 ON DELETE CASCADE 는 남겨 둔다. soft delete 에서는 타지 않지만,
-- 영구 삭제(purge)를 만들 때 다시 쓸모가 있다.
