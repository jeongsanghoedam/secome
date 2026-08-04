-- 프로젝트 초대 코드: 프로젝트당 항상 활성 코드 1개, 만료 없음.
-- 재발급하면 컬럼을 덮어써 기존 코드를 즉시 무효화한다 (별도 이력 테이블 없음).
-- PostgreSQL의 UNIQUE 제약은 NULL을 여러 개 허용하므로 미발급 프로젝트도 문제없다.
ALTER TABLE project ADD COLUMN invite_code VARCHAR(8);
ALTER TABLE project ADD CONSTRAINT uk_project_invite_code UNIQUE (invite_code);
