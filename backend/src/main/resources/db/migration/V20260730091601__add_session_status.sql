-- 세션 시작/종료 API: Session.status/startedAt/endedAt 매핑 대상 컬럼.
-- 기존 행은 시작한 적 없는 계획 상태이므로 NOT_STARTED로 백필한다.
ALTER TABLE meeting_session ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED';
ALTER TABLE meeting_session ADD COLUMN started_at TIMESTAMP;
ALTER TABLE meeting_session ADD COLUMN ended_at TIMESTAMP;
