-- member 가 없는 project_member 행을 지운다.
--
-- prod 스키마는 Flyway 도입 전 Hibernate ddl-auto 로 쌓였고 V1 은 baseline 으로 기록만
-- 됐다(application-prod.yml 참고). ProjectMember 는 규칙 2에 따라 Member 를 참조하지 않고
-- memberId(Long) 로 들고 있어서 Hibernate 는 FK 를 만들지 않는다 — 즉 V1 에 적어 둔
-- project_member.member_id → member(id) FK 는 로컬/dev 에만 있고 prod 에는 없다.
-- 그래서 prod 에는 member 가 사라진 뒤 남은 고아 행이 있고, 이 행이
-- V20260730150115 의 chat_room_member 백필에서 FK 위반(23503)으로 배포를 세웠다.
--
-- 파일명 타임스탬프를 만든 시각이 아니라 V20260730150115 보다 낮게 잡았다. 정리가 그
-- 백필보다 먼저 실행돼야 하고, 이미 그 마이그레이션이 적용된 환경(dev)에서는
-- out-of-order=true 가 이 낮은 버전을 나중에라도 적용해 준다 — 기존 파일을 고쳐
-- checksum 을 깨뜨리지 않으려는 선택이다.
--
-- 참조 대상이 없는 멤버십은 이미 아무 의미가 없어서 되살릴 것이 없다.
DELETE FROM project_member pm
WHERE NOT EXISTS (SELECT 1 FROM member m WHERE m.id = pm.member_id);
