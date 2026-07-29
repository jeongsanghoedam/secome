-- 회의 예약 취소: Meeting.canceledAt 매핑 대상 컬럼.
-- NULL 이 "취소되지 않음"을 뜻하므로(Meeting.isCanceled) NOT NULL 로 만들지 않는다.
-- 기존 행은 취소된 적이 없어 NULL 이 그대로 맞는 값이라 백필도 필요 없다.
ALTER TABLE meeting ADD COLUMN canceled_at TIMESTAMP;
