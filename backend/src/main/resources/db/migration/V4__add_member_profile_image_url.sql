-- 유저 정보 조회 API: Member.profileImageUrl 매핑 대상 컬럼.
-- 소셜 로그인에서 받은 프로필 이미지 URL 을 담는다.
-- 기존 행은 가입 시점에 받아둔 값이 없어 NULL 이 맞는 값이므로 백필하지 않는다.
ALTER TABLE member ADD COLUMN profile_image_url VARCHAR(500);
