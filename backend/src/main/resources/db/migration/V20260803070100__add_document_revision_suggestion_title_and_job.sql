-- documentTitle: 폴링 응답에 문서 제목을 실어야 하는데, 매번 documents를 다시 조회하면
-- 그 사이 문서가 소프트 삭제됐을 때 제목을 못 채운다. 생성 시점에 스냅샷해 둔다.
ALTER TABLE document_revision_suggestions ADD COLUMN document_title VARCHAR(300) NOT NULL DEFAULT '';

-- jobId: 같은 회의에 잡을 여러 번 만들면(이전 잡이 끝난 뒤) meetingId만으로는 예전 잡과
-- 새 잡이 섞인다. 한 번의 잡 생성 호출에서 만든 제안들을 묶는 키.
ALTER TABLE document_revision_suggestions ADD COLUMN job_id UUID NOT NULL DEFAULT gen_random_uuid();
CREATE INDEX idx_document_revision_suggestions_job_id ON document_revision_suggestions (job_id);
