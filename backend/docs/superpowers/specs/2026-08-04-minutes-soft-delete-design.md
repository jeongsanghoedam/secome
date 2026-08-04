# 회의록 삭제·복구 (soft delete) 설계

- 날짜: 2026-08-04
- 브랜치: `feat/delete-meetinglog-397`
- 선행 설계: [2026-08-03 문서·폴더 soft delete](2026-08-03-soft-delete-design.md)

## 목표

회의록(`minutes` 도메인)에 삭제를 만든다. 문서·폴더와 같은 휴지통 방식이되, 회의록은
**복구 API 까지 이번에 함께** 만든다.

**이번 범위가 아닌 것** — 문서·폴더 복구(묶음 복구라 별개 설계), 휴지통 목록 화면, `deleted_by`.

## 왜 재생성이 아니라 복구인가

처음엔 "지우고 다시 생성(POST)" 흐름을 검토했다. 그러나 생성이 AI 서버에 보내는 것은 회의
발화(STT) 전체뿐이고 템플릿·프롬프트 선택지가 없다(`ai/docs/API.md 4.2`). 발화는 회의가
끝나면 고정이므로 **재생성해도 거의 같은 회의록이 나온다.** 내용이 마음에 안 들면 답은 이미
있는 수정(PATCH)이고, 지운 걸 되돌리고 싶으면 답은 복구다. 재생성은 어느 쪽의 답도 아니다.

## 핵심 결정

### 1. `UNIQUE (meeting_id)` 를 그대로 둔다 — 지운 행이 자리를 차지하는 게 설계다

회의록은 살았든 지워졌든 **회의당 최대 1개**다.

- 재생성 금지가 DB 차원에서 강제된다 (지운 행이 유니크 자리를 차지).
- 복구 대상이 항상 명확하다 — 문서·폴더 복구의 "묶음 키" 고민이 아예 없다.
- 부분 유니크 인덱스가 필요 없어 마이그레이션이 `ADD COLUMN` 한 줄이고, H2 테스트 걱정도 없다.

### 2. API 세 조각

```
DELETE /meetings/{meetingId}/minutes            → 204. deleted_at 만 찍는다
PATCH  /meetings/{meetingId}/minutes/restore    → 200 + 회의록 본문. deleted_at 을 NULL 로
POST   /meetings/{meetingId}/minutes (기존)     → 지워진 회의록이 있으면 409 MINUTES_005
```

- 복구가 PATCH + 동사 세그먼트인 것은 폴더 이동(`PATCH /folders/{id}/move`)과 같은 관례다.
- 복구 응답에 회의록 본문을 실어 프론트가 재조회 없이 바로 그린다.
- 권한은 셋 다 **프로젝트 멤버** — 조회·수정과 같은 기준이고, 삭제가 되돌릴 수 있으니
  좁힐 이유가 없다(문서·폴더와 같은 논리).

### 3. 조회 필터 — `@SQLRestriction("deleted_at IS NULL")`

문서·폴더와 같은 방식. `findByMeetingId` 등 모든 조회에서 지워진 행이 자동으로 빠진다.

파생 효과 (전부 의도한 것):

- 지워진 회의록 조회·수정 → 404 `MINUTES_001`. 재삭제도 404.
- `DocumentRevisionJobService`(문서 수정 제안)가 `getMinutes` 를 부르므로, 지워진 회의록으로는
  수정 제안 작업을 만들 수 없다 → 404.
- 프론트의 회의록 목록에서 "아직 생성 안 됨"과 "지워짐"이 같은 404 로 보인다. 구분하지 않는
  것이 의도다 — 사용자에게는 둘 다 "회의록 없음"이다.

### 4. 복구는 네이티브 UPDATE — `@SQLRestriction` 을 우회하는 유일한 방법

필터 때문에 JPA 로는 지워진 행을 읽을 수 없다. 복구는 읽을 필요가 없다:

```sql
UPDATE meeting_minutes SET deleted_at = NULL
WHERE meeting_id = :meetingId AND deleted_at IS NOT NULL
```

네이티브 쿼리는 필터를 타지 않는다. 영향 행이 0이면 404 `MINUTES_001` — 살아 있는 회의록에
복구를 불러도(0행) 404 다. 멱등 200 안도 검토했으나 404 쪽이 단순해서 이걸 택했다(사용자 확인).

복구 후 `findByMeetingId` 로 다시 읽어(이제 보인다) 본문을 응답에 싣는다.

`@Version` 은 네이티브 UPDATE 로 안 바뀌지만 문제없다 — 삭제가 엔티티 변경이라 그때 이미
버전이 올라갔고, 삭제 전에 읽어 둔 낡은 편집본은 복구 후 저장 시 버전 충돌(`MINUTES_002`)로
막힌다. 오히려 맞는 동작이다.

### 5. 생성 전 검사를 "지워진 것 포함"으로 — AI 토큰 fail-fast

지금 `requireNoExistingMinutes` 는 `findByMeetingId` 라 필터에 걸려 지워진 회의록을 못 본다.
그대로 두면: 검사 통과 → **AI 호출 3분(gpt-5)** → INSERT 가 유니크 제약 위반 → 409.
결과 코드는 맞지만 토큰이 낭비된다. 빈 발화를 AI 호출 전에 막는 기존 가드와 같은 정신으로,
네이티브 exists 로 바꿔 **AI 호출 전에** 끊는다:

```sql
SELECT EXISTS (SELECT 1 FROM meeting_minutes WHERE meeting_id = :meetingId)
```

- 살아 있는 회의록 존재 → 기존대로 409 `MINUTES_003`
- 지워진 회의록 존재 → **409 `MINUTES_005` "삭제된 회의록이 있습니다. 복구해서 사용해주세요."**
  프론트가 이 코드로 복구 버튼을 띄울 수 있다.

두 경우를 나누려면 exists 하나로는 부족하다 — `deleted_at` 을 함께 읽는 네이티브 한 개로 해결한다
(행 없음 / 살아 있음 / 지워짐 3분기).

### 6. 문서·폴더와 다른 점 두 가지 (일부러 다르다)

| | 문서·폴더 | 회의록 | 왜 다른가 |
| --- | --- | --- | --- |
| `delete()` 의 최초 시각 유지 가드 | 있음 | **없음** | 가드는 폴더 연쇄 삭제의 재삭제 때문이었다. 회의록은 연쇄가 없고 재삭제는 404 로 도달 불가 |
| 시각 타입 | `LocalDateTime` | **`Instant`** | 엔티티가 이미 전부 `Instant` 다. 파일 안의 일관성이 우선 |

삭제는 `saveAndFlush` + 낙관적 락 충돌 시 `MINUTES_002` 변환 — `updateMinutes` 와 같은 모양.
편집과 삭제가 겹치면 500 대신 "다른 사용자가 먼저 수정했습니다"가 나간다.

## 스키마

```sql
ALTER TABLE meeting_minutes ADD COLUMN deleted_at TIMESTAMP;
```

인덱스 불필요 — 조회는 전부 유니크 인덱스가 있는 `meeting_id` 단건이다.
파일명 타임스탬프는 팀 관례에 따라 KST 로 짓는다(직전 머지에서 KST 로 정리함).

## 바뀌는 파일

```
minutes/domain/MeetingMinutes.java              @SQLRestriction, deletedAt(Instant), delete(Instant)
minutes/domain/MeetingMinutesRepository.java    restore UPDATE, 상태 조회(3분기) 네이티브
minutes/application/MeetingMinutesService.java  deleteMinutes, restoreMinutes
minutes/application/MeetingMinutesGenerationService.java   검사를 3분기로 교체
minutes/application/MeetingMinutesDeletedException.java    신규 (MINUTES_005)
minutes/presentation/MeetingMinutesController.java         DELETE, PATCH /restore
global/ErrorCode.java                           MINUTES_005 추가
```

컨트롤러에 Swagger 애노테이션을 붙이지 않는다 — 이 컨트롤러의 기존 메서드들이 안 쓰고 있고,
파일 안의 일관성이 우선이다.

## 에러 정리

| API | 에러 |
| --- | --- |
| DELETE | 404 `MINUTES_001` (없음·이미 삭제) · 403 `MEETING_004` (멤버 아님) |
| PATCH /restore | 404 `MINUTES_001` (복구할 삭제된 회의록 없음) · 403 `MEETING_004` |
| POST (기존) | 409 `MINUTES_003` (살아 있는 회의록 존재) · **409 `MINUTES_005` (지워진 회의록 존재, 신규)** |

## 테스트

| 확인할 것 | 어디서 |
| --- | --- |
| 지운 회의록이 `findByMeetingId` 에서 빠짐, 복구하면 다시 보임, 상태 조회가 3분기를 맞게 돌려줌 | `MinutesSoftDeleteTest` (신규 `@DataJpaTest`) |
| 삭제가 `deleted_at` 을 찍음 · 멤버 아니면 403 · 없으면 404 | `MeetingMinutesServiceTest` |
| 복구가 본문을 돌려줌 · 복구할 게 없으면 404 | `MeetingMinutesServiceTest` |
| 지워진 회의록 존재 시 **AI 를 부르기 전에** `MINUTES_005` | `MeetingMinutesGenerationServiceTest` |
| DELETE 204/404/403 · restore 200/404 | `MeetingMinutesControllerTest` |

## 커밋 순서

```
1. feat  회의록 삭제·복구 API (deleted_at + @SQLRestriction 포함)
2. feat  재생성 차단 + 복구 안내 (MINUTES_005)
```

처음엔 삭제와 복구를 따로 두려 했으나, 둘을 나누면 1번 커밋만 머지된 상태가 "지우면 되돌릴
길이 없다"가 되어 이 설계의 전제(삭제는 되돌릴 수 있다)를 깨뜨린다. 한 단위로 묶었다.

2번은 기존 엔드포인트(POST)의 동작을 바꾸므로 따로 뒀다 — 리뷰어가 1번은 받고 2번만
되돌리는 판단이 성립하는 경계다.

## API 명세 (구현 후 노션 반영)

- 신규 페이지 2개: 회의록 삭제, 회의록 복구 (Index=회의록)
- 회의록 생성 페이지: 에러 표에 `MINUTES_005` 추가
- 회의록 조회 페이지: "지워진 회의록은 404" 한 줄
