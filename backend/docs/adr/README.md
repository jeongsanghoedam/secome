# ADR (Architecture Decision Records)

되돌리기 어렵거나 두고두고 영향을 주는 **결정의 이유**를 남기는 곳이다.
코드는 "무엇을 했는가"를 보여주지만 "**왜 그렇게 했는가**"는 시간이 지나면 사라진다.
6개월 뒤 "이거 왜 이렇게 짰지?"를 막기 위한 문서다.

## 언제 쓰나

- 되돌리는 비용이 큰 결정 (DB, 인증 방식, 도메인 경계, 외부 의존성 선택)
- 여러 대안 중 하나를 고른 결정 — 왜 나머지를 버렸는지가 중요할 때
- 나중에 "왜 안 그랬어?"라고 물을 법한 결정 (일부러 **안 한** 것도 기록 대상)

> 사소하거나 쉽게 되돌릴 수 있는 결정은 쓰지 않는다. 코드나 커밋 메시지로 충분한 건 ADR 로 만들지 않는다.

## 문서 구성

각 ADR 은 아래 다섯 항목으로 쓴다.

| 항목 | 담는 것 |
| --- | --- |
| **맥락 (Context)** | 어떤 문제·압력이 있어 이 결정이 필요했는가. 배경과 제약. |
| **결정 (Decision)** | 무엇을 결정했는가. 한 문장으로 단언한다. |
| **근거 (Rationale)** | 왜 이 결정인가. 검토한 대안과 그것을 버린 이유. |
| **결과 (Consequences)** | 이 결정이 가져오는 긍정·부정 영향, 후속 결정에 거는 제약. |
| **관련 (Related)** | 인접 ADR (이어지는·대체하는·충돌하는 결정). |

문서 맨 위에는 짧은 헤더를 둔다 — **번호 · 날짜 · 상태**.
상태는 `Proposed`(제안) · `Accepted`(채택) · `Superseded`(대체됨) · `Deprecated`(폐기) 중 하나다.

## 파일 규칙

- 위치: `backend/docs/adr/`
- 파일명: `NNNN-제목-요약.md` (예: `0001-meeting-domain-boundary.md`). 번호는 4자리, `0001`부터 순번.
- **한 번 `Accepted` 된 ADR 은 고치지 않는다.** 결정이 바뀌면 그 ADR 을 수정하는 게 아니라, 새 ADR 을
  써서 옛 것을 `Superseded` 로 표시하고 서로 `관련`으로 잇는다. ADR 은 덮어쓰는 문서가 아니라 **쌓이는 기록**이다.

## 템플릿

```markdown
# NNNN. 제목

- 날짜: YYYY-MM-DD
- 상태: Proposed | Accepted | Superseded | Deprecated

## 맥락 (Context)

어떤 문제·압력이 있어 이 결정이 필요했는가.

## 결정 (Decision)

무엇을 결정했는가. 한 문장으로.

## 근거 (Rationale)

왜 이 결정인가. 검토한 대안과 버린 이유.

## 결과 (Consequences)

긍정·부정 영향, 후속 결정에 거는 제약.

## 관련 (Related)

- [NNNN. 제목](NNNN-....md)
```

## 목록

| 번호 | 제목 | 상태 |
| --- | --- | --- |
| [0001](0001-domain-first-package-structure.md) | 도메인 우선 패키지 구조 | Accepted |
| [0002](0002-jwt-oauth2-authentication.md) | JWT·OAuth2 인증 모델 | Accepted |
| [0003](0003-postgresql.md) | PostgreSQL 채택 | Accepted |
| [0004](0004-common-error-response.md) | 공통 예외 응답 형식 | Accepted |
| [0005](0005-meeting-end-consistency.md) | 회의 종료(`/end`)의 DB·LiveKit 정합성 처리 | Proposed |
| [0006](0006-notification-domain-dependency.md) | 알림 도메인 의존 방식 | Accepted |
| [0007](0007-flyway-schema-migration.md) | 스키마 관리를 Flyway로 전환하고 FK를 DB 제약으로 명시 | Accepted |
| [0008](0008-meeting-join-cutoff-by-explicit-end.md) | 회의 입장 마감 기준을 명시적 종료로 통일 | Accepted |
| [0009](0009-host-disconnect-on-demand-self-claim.md) | 호스트 부재 시 참가자 본인의 온디맨드 셀프 클레임 허용 | Accepted |
| [0010](0010-exception-boundary-and-ceiling.md) | 예외 전략: 경계에서 변환하고, 레이어마다 상한을 둔다 | Proposed |
| [0011](0011-core-document-draft-domain-boundary.md) | 핵심 문서·변경 초안(Draft)·변경 이력의 도메인 경계 | Proposed |
| [0012](0012-folder-entity-over-document-self-reference.md) | 문서 자기참조 대신 폴더 엔티티로 계층을 표현한다 | Accepted |
| [0013](0013-outbound-port-for-external-systems.md) | 외부 시스템 연결은 `application` 이 소유한 포트 뒤에 둔다 | Proposed |
| [0014](0014-thin-project-assistant-integration.md) | 챗봇(프로젝트 어시스턴트) 연동은 얇게 둔다 | Proposed |
| [0015](0015-support-package-for-shared-technical-ports.md) | 도메인 둘 이상이 쓰는 기술 기능은 `support` 에 둔다 | Proposed |
| [0016](0016-public-upload-bucket-without-access-control.md) | 업로드 파일은 익명 읽기 + 만료 없는 주소로 연다 | Proposed |
| [0017](0017-markdown-as-single-content-format.md) | 본문 저장 포맷을 마크다운으로 통일한다 (WYSIWYG 입력은 유지) | Proposed |
| [0018](0018-ai-call-rate-limit.md) | AI 호출 제한은 회원별 요청 횟수를 고정 윈도로 세고, 메모리에 둔다 | Proposed |
| [0019](0019-timeline-domain-with-readers.md) | 연혁은 별도 도메인으로 두고, 타 도메인은 Reader 로만 읽는다 | Proposed |
| [0020](0020-timeline-entry-body-as-json.md) | 연혁 항목 본문을 정규화하지 않고 JSON 으로 저장한다 | Proposed |
