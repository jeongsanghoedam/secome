-- 질문 원문 스냅샷. 질문 세트는 프론트 상수라 서버는 답변과 함께 문구를 그대로 받아 저장한다.
-- nullable 인 이유: 이미 저장된 행에는 문구가 없고, 지어내서 백필하지 않는다.
-- 문구가 없는 옛 행은 AI 페이로드 구성에서 제외한다.
ALTER TABLE project_interview_answer ADD COLUMN question_text TEXT;

-- question_key 는 별도 배포의 마이그레이션에서 드랍하지만, 그 전에 코드가 먼저 questionKey 를
-- 그만 보낸다. NOT NULL 이 남아 있으면 그 사이 신규 프로젝트의 인터뷰 INSERT 가 전부 제약
-- 위반으로 실패한다. 컬럼이 남아 있는 과도기에도 안전해야 한다.
ALTER TABLE project_interview_answer ALTER COLUMN question_key DROP NOT NULL;
