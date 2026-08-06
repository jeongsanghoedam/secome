# 0019. 연혁은 별도 도메인으로 두고, 타 도메인은 Reader 로만 읽는다

- 날짜: 2026-08-06
- 상태: Proposed

## 맥락 (Context)

프로젝트 연혁(`backend/docs/spec/project-timeline.md`)은 한 주치 회의·회의록·문서 변경을
모아 항목 하나를 만들어 저장한다. 읽어야 하는 도메인이 넷이다 — `meeting`(구간에 시작한
회의), `minutes`(회의록 본문), `document`(적용된 갱신과 새 문서), `project`(멤버십).
그리고 자기 엔티티(`TimelineEntry`)와 자기 규칙(한국 시각 주차 경계, 제안 동결)을 가진다.

여러 도메인을 읽어 조립하는 선례가 이미 있다 — `graph` 다. 그런데 `GraphService` 는
`Document`·`DocumentRepository`·`Meeting`·`MeetingRepository`·`MeetingMinutes`·
`MeetingMinutesRepository` 를 **직접 import** 한다. AGENTS.md 규칙 2("다른 도메인의 엔티티를
직접 가져다 쓰지 않는다")에 어긋난다. 같은 파일에서 `FolderReader`·`ProjectMembershipReader`
는 `application` 을 거치고 있어 한 클래스 안에서도 방식이 갈린다.

연혁을 어디에 두고 다른 도메인을 어떻게 읽을지 정해야 했다.

## 결정 (Decision)

**연혁은 `timeline` 최상위 도메인으로 두고, 다른 도메인의 데이터는 그 도메인의 `application`
에 있는 Reader 를 통해서만 읽는다. `graph` 의 방식(Repository 직접 참조)을 따르지 않는다.**

## 근거 (Rationale)

- **왜 별도 도메인인가.** 연혁은 넷을 다 읽으므로 어느 하나에 넣으면 그 도메인이 나머지 셋을
  직접 의존하게 된다. 그리고 "구간", "제안 동결" 같은 규칙은 `document` 의 말도 `meeting` 의
  말도 아니다. 자기 엔티티와 자기 말을 가진 것은 자기 패키지를 갖는다(ADR 0001).

- **왜 Reader 인가.** 규칙 2 그대로다. 연혁이 `Document`·`MeetingMinutes` 엔티티를 직접 잡으면
  그쪽 필드 하나 바꿀 때 연혁이 같이 깨진다. Reader 는 `record` 를 돌려줘 그 연결을 끊는다.
  레포에 이미 `FolderReader`·`MeetingTranscriptReader`·`ProjectMembershipReader` 라는
  같은 모양의 선례가 있다.

- **왜 `graph` 를 따라가지 않나.** `graph` 는 요청마다 전부 다시 계산하는 **읽기 전용 조회**라
  결합이 드러날 일이 적다. 연혁은 **읽은 것을 저장하고, 그 저장물이 다음 구간의 입력이 된다**
  — 잘못 읽은 것이 누적된다. 그리고 `graph` 의 방식은 이미 규칙 위반이라, 따라가면 고쳐야 할
  곳이 한 군데에서 두 군데로 늘어난다.

- **검토했지만 버린 대안**
  1. **`graph` 방식(Repository 직접 참조)** — 파일 서너 개를 아끼지만 규칙 위반을 늘린다.
     아끼는 것이 되돌리는 비용보다 작다.
  2. **`minutes` 안에 두기** — 연혁의 절반은 문서 변경이라 `minutes` 가 `document` 를 직접
     의존하게 된다. `document` 가 회의록을 참조하는 경로가 이미 있어 규칙 3(순환 금지)에
     걸릴 위험도 생긴다.
  3. **`support` 로 올리기** — `support` 는 도메인 언어가 없는 기술 기능 자리다(ADR 0015).
     연혁은 도메인 언어 덩어리라 맞지 않고, `support` 는 도메인을 import 하지 못한다.

## 결과 (Consequences)

- Reader 가 셋 새로 생긴다 — `meeting`·`minutes`·`document` 의 `application` 에 하나씩.
  각 Reader 는 `record` 를 돌려주고, `timeline` 은 타 도메인 엔티티를 import 하지 않는다.
- 의존 방향이 `timeline → (meeting|minutes|document|project).application` 한 방향으로 고정된다.
  그 도메인들은 `timeline` 을 모른다 — 규칙 3 을 지킨다.
- **기존 코드는 이 결정의 적용 대상이 아니다.** `graph` 만이 아니다 —
  `document/application/DocumentService`, `document/application/ProjectTreeService`,
  `folder/application/FolderService` 도 `project.domain.ProjectRepository` 를 직접 주입한다.
  네 군데다. 지금 다 고치면 이 기능과 무관한 변경이 섞인다. 그 파일들을 손댈 일이 생기면 그때
  같은 방식으로 옮긴다. 그때까지 레포에 두 방식이 공존한다 — **알고 남기는 빚이다.**
- Reader 에 메서드를 추가할 때는 좁게 만든다. "그 도메인의 모든 것"을 여는 창구가 되면
  Repository 를 직접 쓰는 것과 같아져 이 결정이 무의미해진다.
- 조립에 필요한 재료가 늘 때마다 남의 도메인에 파일을 건드려야 한다. Repository 를 직접 쓰는
  것보다 손이 더 간다 — 그 비용을 알고 치른다.

## 관련 (Related)

- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md) — 이 결정이 따르는 상위 원칙
- [0015. 도메인 둘 이상이 쓰는 기술 기능은 `support` 에 둔다](0015-support-package-for-shared-technical-ports.md) — `support` 를 버린 근거
- [0020. 연혁 항목 본문을 정규화하지 않고 JSON 으로 저장한다](0020-timeline-entry-body-as-json.md) — 같은 기능의 저장 형태 결정
