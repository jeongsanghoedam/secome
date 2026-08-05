-- 프로젝트 대표 이미지.
--
-- 공개 주소가 아니라 저장소의 objectKey 만 담는다. 주소에는 endpoint 와 버킷 이름이 섞여
-- 있어서, 저장해 두면 배포 환경을 옮기거나 도메인이 바뀔 때 과거 행이 전부 낡은 주소를
-- 가리킨다 (docs/adr/0016-public-upload-bucket-without-access-control.md).
--
-- NULL 이 "대표 이미지 미설정"이다. 폴백 이미지는 프론트가 처리하므로 백필하지 않는다.
ALTER TABLE project ADD COLUMN image_key VARCHAR(255);
