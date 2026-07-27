-- 문서 계층 구조. 문서가 다른 문서를 부모로 갖고, 최상위 문서는 NULL 이다.
-- 기존 행은 전부 최상위 문서로 남는다.
ALTER TABLE documents ADD COLUMN parent_id UUID REFERENCES documents (id);

-- 트리 조회가 project_id 로 전부 긁어온 뒤 parent_id 로 엮으므로 부모 기준 조회를 받쳐준다.
CREATE INDEX idx_documents_parent_id ON documents (parent_id);
