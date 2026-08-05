-- 회의록 삭제를 되돌릴 수 있게 한다. 행을 지우지 않고 deleted_at 을 찍는다.
-- 설계 근거는 docs/superpowers/specs/2026-08-04-minutes-soft-delete-design.md 참고.
--
-- uk_meeting_minutes_meeting_id 는 일부러 그대로 둔다. 지운 행이 유니크 자리를
-- 차지하는 것이 "재생성 금지"를 DB 차원에서 강제한다 — 되돌리는 길은 복구뿐이다.
ALTER TABLE meeting_minutes ADD COLUMN deleted_at TIMESTAMP;
