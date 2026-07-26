-- 문서 수정 API: Document.updatedAt(@LastModifiedDate) 매핑 대상 컬럼.
-- 기존 행은 수정된 적이 없으므로 created_at 으로 채운 뒤 NOT NULL 로 만든다.
ALTER TABLE documents ADD COLUMN updated_at TIMESTAMP;
UPDATE documents SET updated_at = created_at WHERE updated_at IS NULL;
ALTER TABLE documents ALTER COLUMN updated_at SET NOT NULL;
