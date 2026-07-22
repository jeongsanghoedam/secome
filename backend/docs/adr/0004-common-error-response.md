# 0004. 공통 예외 응답 형식

- 날짜: 2026-07-21
- 상태: Accepted

## 맥락 (Context)

프로젝트 최초의 REST API(회의 생성)를 만들면서, 클라이언트가 일관되게 다룰 수 있는 오류 응답 형식이
필요해졌다. 엔드포인트마다 오류 모양이 다르면 프론트가 케이스별로 분기해야 한다.

## 결정 (Decision)

모든 예외를 공통 JSON `{ timestamp, status, code, message, path }` 로 응답한다. 오류 코드는
`{도메인}_{번호}` 규칙을 따른다(예: `COMMON_001`, `MEETING_004`). `@RestControllerAdvice`(`GlobalExceptionHandler`)가
예외를 `ErrorCode` 로 매핑한다.

## 근거 (Rationale)

- 고정된 스키마 → 프론트가 오류 처리 로직을 하나로 통일할 수 있다.
- `code`(기계용 식별자)와 `message`(사람용 설명)를 분리해, 문구가 바뀌어도 클라이언트 분기는 `code` 로 안정적이다.
- 도메인 접두어로 코드 충돌을 막고 소유를 명확히 한다.

## 결과 (Consequences)

- (+) 응답이 일관되고, 프론트 처리와 오류 케이스 식별이 단순해진다.
- (−/제약) 매핑되지 않은 예외는 기본 500 으로 떨어진다 → 새 도메인 예외가 생기면 그때마다 핸들러와 `ErrorCode` 를
  등록해야 한다. 현재는 요청 검증 실패(`MethodArgumentNotValidException` → `COMMON_001`)와 도메인 경계 위반
  (`NotTeamMemberException` → `MEETING_004`)이 매핑돼 있다.
- 코드 번호는 `ErrorCode` enum 한 곳에서 관리해 중복을 피한다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md)
