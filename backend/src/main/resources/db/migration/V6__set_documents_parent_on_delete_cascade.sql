-- 부모 문서를 지우면 하위 트리도 함께 지운다. 폴더를 지우는 것과 같은 동작이다.
-- V5 는 컬럼 선언에 REFERENCES 를 붙여 FK 이름을 지정하지 않았으므로
-- PostgreSQL 기본 규칙(<테이블>_<컬럼>_fkey)으로 생성된 제약을 떼고 다시 건다.
ALTER TABLE documents DROP CONSTRAINT documents_parent_id_fkey;

ALTER TABLE documents
    ADD CONSTRAINT fk_documents_parent_id
        FOREIGN KEY (parent_id) REFERENCES documents (id)
        ON DELETE CASCADE;
