-- AI가 회의 세션(안건) 하나의 분석을 마치면 채워지는 요약. 기존 세션은 없어서 NULL이 맞는 값이라 백필하지 않는다.
ALTER TABLE meeting_session ADD COLUMN summary TEXT;
