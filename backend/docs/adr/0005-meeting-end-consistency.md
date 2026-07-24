# 0005. 회의 종료(`/end`)의 DB·LiveKit 정합성 처리

- 날짜: 2026-07-22
- 상태: Proposed

## 맥락 (Context)

`POST /api/meetings/{meetingId}/end`는 호스트가 회의를 즉시 종료하는 API다. 내부적으로 LiveKit
room을 삭제(전원 강제 접속 종료)하고, DB에 종료 사실을 기록한다. 이 두 작업은 서로 다른 시스템(DB,
외부 LiveKit HTTP API)에 걸쳐 있어 원자적으로 묶을 수 없고, 같은 회의에 대해 `/end`가 중복 호출되거나
`/join`과 동시에 호출되는 경우까지 고려해야 한다. 구현설계 문서(`명세/구현설계/회의 종료(POST end)
구현설계.md`)를 여러 차례 리뷰하며 아래 결정에 이르렀다 — 이 결정들은 되돌리기 번거롭고, "왜 분산 락이나
2PC를 안 썼는지" 나중에 다시 물어볼 법한 결정이라 ADR로 남긴다.

## 결정 (Decision)

회의 종료는 `Meeting`에 `endStartedAt`(선점)·`endedAt`(완료) 두 nullable `Instant`와 `@Version`
낙관적 락을 두어 "DB 선점(`beginEnding`+`save`) → LiveKit room 삭제 → DB 완료(`end`+`save`)"
순서로 처리한다. 상태를 표현하는 별도 `status` enum이나 `ACTIVE`/`ENDING`/`ENDED` 3값 컬럼은 만들지
않는다. 전체를 하나의 `@Transactional`로 묶지 않고, 회의 단위 분산 락도 도입하지 않는다. `/join`은
`endStartedAt`/`endedAt` 중 하나라도 있으면(`isJoinClosed()`) 입장을 막지만, 그 판정 이후 토큰이 실제로
클라이언트에 쓰이기까지의 구간에 남는 레이스는 막지 않고 알려진 잔여 위험으로 수용한다.

## 근거 (Rationale)

- **왜 `endStartedAt`/`endedAt` 두 nullable 필드인가, `status` enum이 아닌가.** 이 도메인에서 필요한
  상태는 정확히 세 가지(안 끝남/선점됨/완료됨)이고, 두 nullable 타임스탬프의 조합만으로 완전히
  표현된다 — 각 상태에 "언제 그 상태가 됐는가"까지 같이 담기는 부가 이득도 있다. `status` enum
  컬럼을 추가하면 이 정보를 별도로 또 저장해야 한다. 대신 이 방식은 "허용되는 null 조합"(둘 다
  null / `endStartedAt`만 / 둘 다 있음, `endedAt`만 있고 `endStartedAt`이 null인 조합은 불허)을 도메인
  메서드(`beginEnding`/`end`의 상태 전이 가드, 구현설계 §5)가 스스로 지켜야 하는 대가가 있다 —
  이 프로젝트에 이런 nullable 플래그 상태 표현의 기존 관례가 있어서 고른 것은 아니다(AGENTS.md
  규칙 6 — 값이 실제로 세 가지로 늘어난 지금 시점에 고른 결정).
- **왜 "선점"과 "완료"를 분리했는가.** 처음에는 `endedAt` 하나로 "DB를 먼저 종료 확정 → LiveKit
  삭제" 순서를 시도했는데, `deleteRoom` 실패 시 DB가 이미 "완료"로 확정돼 있어 재시도할 방법이
  없었다(같은 회의에 `/end`를 다시 불러도 "이미 종료됨"으로 404). LiveKit 호출 실패는 정상적으로
  대비해야 하는 장애이지 무시할 수 있는 극단적 사례가 아니므로, "선점(재시도 가능)"과 "완료(재시도
  불가)"를 구분해 `deleteRoom` 실패 후에도 다음 `/end` 호출이 선점 단계를 건너뛰고 곧장 재시도할 수
  있게 했다.
- **왜 `@Transactional`로 전체를 묶지 않는가.** 서비스 메서드를 트랜잭션으로 감싸면 `deleteRoom`
  외부 HTTP 호출 동안 DB 커넥션을 붙잡게 된다. `save()` 각각은 Spring Data가 자체적으로 트랜잭션을
  걸어 원자적으로 실행되므로, 굳이 더 넓은 트랜잭션 경계가 필요하지 않다고 판단했다. 대신 "선점"과
  "완료"를 별개의 `save()`로 나눈 대가로, 두 `save()` 사이에 `meeting` 엔티티가 detach되어 반환값을
  반드시 재할당해야 한다는 제약이 생겼다(구현설계 §4 참고 — 안 하면 경쟁 없이도 매번 낙관적 락
  충돌이 남).
- **왜 분산 락을 안 썼는가.** `@Version` 낙관적 락은 `/end`끼리의 쓰기 충돌은 완전히 막지만, `/join`
  처럼 읽기만 하고 그 스냅샷을 근거로 별도 행동(LiveKit 호출, 토큰 발급)을 하는 요청과의 경쟁까지는
  막지 못한다(TOCTOU). 이걸 완전히 없애려면 회의 단위 분산 락이나 `/join`·`/end`가 같은 DB 잠금을
  공유하는 임계 구역이 필요한데, 이 프로젝트 규모에서 그 비용은 과하다고 판단했다. 대신 `/join`이
  LiveKit 호출을 마친 뒤 토큰 발급 직전에 종료 상태를 한 번 더 가볍게 재조회해 발생 가능성을 크게
  낮추는 선에서 타협했다.

## 결과 (Consequences)

- (+/제약) `deleteRoom` 실패 후 **같은 회의에 `/end`가 다시 호출되면** 선점 단계를 건너뛰고 곧장
  재시도한다. 다만 이건 "누군가 `/end`를 다시 부른다"는 전제에서만 성립한다 — 자동 재시도나 복구
  배치는 제공하지 않으므로, 클라이언트가 재호출하지 않거나 선점 저장 직후 서버가 죽으면 그 회의는
  `ENDING`(`endStartedAt`만 설정, `endedAt`은 null) 상태로 무기한 남을 수 있다. 지금은 배치를 만들지
  않고 알려진 운영 위험으로만 남긴다 — 필요해지면 아래 조회로 오래 `ENDING`에 머문 회의를 찾아
  수동으로 `/end`를 재호출하거나 정리할 수 있다.
  ```sql
  SELECT id, end_started_at
  FROM meeting
  WHERE end_started_at IS NOT NULL
    AND ended_at IS NULL
    AND end_started_at < NOW() - INTERVAL '10 minutes';
  ```
- (+) 중복 `/end`, `/end`와 `/join`의 대부분의 겹침은 `@Version` + `isJoinClosed()`로 막힌다.
- (−/제약) `/join`의 마지막 재확인 이후 ~ 클라이언트가 실제로 LiveKit에 연결하기까지의 구간은
  방지되지 않는다. 아주 드물게 "이미 종료된 회의에 참가자가 실제로 접속"하는 상황이 가능하다 —
  완전히 막으려면 회의 단위 락이나 LiveKit 측 추가 검증이 필요하며, 지금은 도입하지 않는다.
- (−/제약, 실서비스 전환 시점에 재검토) `Meeting`에 `@Version`을 신규로 붙이므로, 원칙적으로는
  기존 회의 행의 `version` 컬럼이 `NULL`인 채로 남으면(`ddl-auto: update`는 nullable로만 컬럼을
  추가함) 그 회의들은 낙관적 락 비교 실패나 `merge`/`persist` 오판 등으로 `/end`가 영구히 실패한다.
  다만 이 프로젝트는 아직 서비스 출시 전이고 현재는 `ddl-auto: create`로 개발 중이라(재기동마다
  스키마를 새로 만듦) 보존해야 할 기존 행이 없어 지금은 이 문제가 발생하지 않는다 — 그래서 선행
  마이그레이션 SQL은 만들지 않았다. `ddl-auto: update`로 전환하고 실제 데이터가 쌓이기 시작하면,
  "앱 기동(컬럼만 nullable로 추가) → 나중에 수동 백필" 순서는 그 사이에 장애 구간을 만들므로 쓰지
  않고, 애플리케이션 배포보다 **먼저** 컬럼 추가·백필·`NOT NULL` 제약까지 끝내는 선행 스키마 변경
  SQL을 그때 다시 작성해 배포 산출물로 관리해야 한다. `end_started_at`/`ended_at`의 PostgreSQL
  타입은 로컬 DB에서 미리 확인해뒀다 — 기존 `start_at`/`created_at`이 `timestamp with time zone`
  이므로 동일하게 `TIMESTAMPTZ`로 맞춘다.
- (제약) 이후 이 흐름에 손을 댈 때, `save()` 반환값을 재할당하지 않는 변경이나 `@Transactional`을
  서비스 메서드 전체에 붙이는 변경은 이 ADR의 전제(각 `save()`가 독립 트랜잭션)를 깨므로 신중해야
  한다. 자연 종료(예정 시각 경과) 회의를 실제로 자동 정리하는 스케줄러나, `/join`의 잔여 레이스를
  완전히 없애는 락 도입은 별도 ADR 대상이다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md)
- [0004. 공통 예외 응답 형식](0004-common-error-response.md)
