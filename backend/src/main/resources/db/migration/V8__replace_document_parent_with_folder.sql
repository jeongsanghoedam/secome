-- 문서 계층을 문서 자기참조에서 폴더 엔티티로 옮긴다. 근거는 docs/adr/0011 참고.
-- 문서는 더 이상 문서를 품지 않고, 자기가 속한 폴더만 가리킨다.

CREATE TABLE folders
(
    id         UUID         PRIMARY KEY,
    project_id BIGINT       NOT NULL REFERENCES project (id),
    -- 폴더는 중첩된다. 부모를 지우면 하위 폴더도 함께 지워진다.
    parent_id  UUID         REFERENCES folders (id) ON DELETE CASCADE,
    name       VARCHAR(255) NOT NULL,
    created_at TIMESTAMP    NOT NULL
);

-- 트리 조회가 프로젝트 단위로 전부 읽은 뒤 parent_id 로 엮는다.
CREATE INDEX idx_folders_project_id ON folders (project_id);
CREATE INDEX idx_folders_parent_id ON folders (parent_id);

-- 문서가 속한 폴더. NULL 이면 폴더에 속하지 않은 최상위 문서다.
-- 폴더를 지우면 그 안의 문서도 함께 지워진다.
ALTER TABLE documents
    ADD COLUMN folder_id UUID REFERENCES folders (id) ON DELETE CASCADE;

CREATE INDEX idx_documents_folder_id ON documents (folder_id);

-- 문서 자기참조 제거. 컬럼을 지우면 V6 의 FK(fk_documents_parent_id)와
-- V5 의 인덱스(idx_documents_parent_id)도 PostgreSQL 이 함께 정리한다.
ALTER TABLE documents DROP COLUMN parent_id;
