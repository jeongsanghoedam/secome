-- 내 읽음 위치. 참조가 아니라 비교에만 쓰는 커서라 FK 를 걸지 않고,
-- 메시지 없는 방은 자연스럽게 NULL 이라 NOT NULL 도 걸지 않는다.
ALTER TABLE chat_room_member ADD COLUMN last_read_message_id BIGINT;

-- 백필: 도입 시점의 기존 메시지는 "읽은 것으로 간주". 안 하면 기능이 켜지는 순간
-- 모든 방이 전체 메시지 수만큼 배지가 뜬다. 메시지 없는 방은 NULL 로 남는다.
UPDATE chat_room_member rm
SET last_read_message_id = (SELECT MAX(m.id) FROM chat_message m WHERE m.chat_room_id = rm.chat_room_id);
