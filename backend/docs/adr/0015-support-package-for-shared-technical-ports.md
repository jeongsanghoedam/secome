# 0015. 도메인 둘 이상이 쓰는 기술 기능은 `support` 에 둔다

- 날짜: 2026-08-03
- 상태: Proposed

## 맥락 (Context)

파일 업로드를 붙이면서 `project`(대표 이미지)와 `chat`(첨부) 두 도메인이 같은 저장소 기능을
필요로 했다. MinIO 에 바이트를 넣고 지우고 공개 주소를 만드는 일이다.

ADR 0013 은 "`application` 이 바깥을 부를 때는 `application` 에 포트를 선언하고
`infrastructure` 가 구현한다"고 정했다. 그런데 그 규칙은 **부르는 쪽이 하나**일 때를 전제한다.
둘이 되면 놓을 자리가 정해지지 않는다.

시도한 순서가 그대로 문제의 목록이다.

1. **`file/` 을 최상위에 뒀다.** 그런데 `domain/` 도 엔티티도 규칙도 없다. `member`·`project` 와
   같은 자리에 두면 "최상위 = 도메인"이라는 전제가 깨진다.
2. **`global/storage/` 로 옮겼다.** 순환은 생기지 않았지만(측정했다) 두 가지가 어긋났다.
   - AGENTS.md 의 `global` 은 "도메인에 속하지 않는 **설정**"이다. 어댑터는 설정이 아니다.
   - 이 코드베이스에는 이미 확립된 패턴이 있었다 — `global/LiveKitConfig` 는 **빈 생성만** 하고
     어댑터(`meeting/infrastructure/LiveKitEgressClient`)는 도메인 안에 있다. `WebPushConfig` ↔
     `notification/infrastructure/WebPushSender` 도 같다. `global` 에 어댑터를 두면 그 첫 예외가
     된다.
   - 부수 효과로 `awssdk` 가 모든 도메인의 컴파일 의존에 전이된다. 모든 도메인이
     `global.BusinessException` 을 쓰기 때문이다. 지금 `awssdk` 는
     `meeting/infrastructure/PresignedRecordingFileLocator` 한 파일에만 있다.

## 결정 (Decision)

**도메인 언어가 없고 도메인 둘 이상이 쓰는 기술 기능은 최상위 `support/` 에 둔다.** 첫 적용은
`support/storage/FileStorage` ← `support/storage/MinioFileStorage` 다.

`global` 과 가르는 기준은 하나다 — **`global` 은 Spring 에게 하는 말이고, `support` 는 우리가
부르는 기능이다.** 부를 메서드가 있으면 `support`, Spring 이 읽기만 하면 `global`.

## 근거 (Rationale)

- **`global` 의 뜻을 지킨다.** `global` 을 "설정과 어댑터"로 넓히면 그 안에 무엇이 있는지
  이름으로 알 수 없게 된다. 새 이름을 하나 만드는 비용이 기존 이름의 뜻을 잃는 비용보다 싸다.
- **의존 전이가 좁다.** `support` 는 쓰는 도메인만 의존한다. `global` 은 전부가 의존한다.
  멀티모듈로 쪼갤 때(AGENTS.md "그때 폴더째 떼면 된다") 차이가 드러난다.
- **버린 대안 — 도메인마다 포트를 하나씩 둔다.** `project/application/ProjectImageStorage` +
  `chat/application/ChatAttachmentStorage` 로 나누면 ADR 0013 을 손대지 않아도 되고 규칙 1이
  컴파일러로 강제된다. 포트 이름도 그 도메인의 말이 된다. 버린 이유는 `putObject`/`delete`/URL
  조립이 두 벌이 되기 때문이다. AGENTS.md 는 중복보다 잘못된 추상화를 경계하지만, 여기 중복되는
  것은 도메인 규칙이 아니라 **벤더 호출 방식**이라 두 벌을 따로 고칠 이유가 생기지 않는다.
  세 번째 용처가 붙으면 세 벌이 된다는 점이 결정적이었다.
- **버린 대안 — `file` 을 도메인으로 승격.** 엔티티도 규칙도 없어서 도메인이라 부를 근거가 없다.
  억지로 만들면 `domain/` 이 빈 채로 남는다.

## 결과 (Consequences)

- **`support` 안에는 레이어를 두지 않는다.** 도메인이 아니라 `application`/`infrastructure` 로
  가를 대상이 아니다. 그래서 **컴파일러가 의존 방향을 막아 주지 않는다** — 부르는 쪽이
  `MinioFileStorage` 를 직접 잡아도 컴파일된다. 인터페이스를 앞에 두는 규율은 사람이 지킨다.
- **인터페이스는 남긴다.** 구현체가 하나뿐이라 규칙 6의 1번에 걸리지 않고, 방향을 뒤집는 것도
  아니라 2번에도 정확히 맞지 않는다. 그럼에도 두는 이유는 **벤더 이름이 도메인에 새지 않게**
  하는 것 하나다. 근거가 2번과 같고 위치만 다르다는 문구를 AGENTS.md 규칙 6에 달아 두었다.
- **`support` 가 잡동사니가 될 위험이 있다.** 그래서 조건을 문서에 박았다 — 한 도메인만 쓰는
  것이면 그 도메인의 `infrastructure` 로 간다. `support` 는 둘 이상일 때만이다.
- **`support` 는 도메인을 import 하지 않는다.** 하면 규칙 3(순환 금지)이 무너진다. 지금
  `support/storage` 는 `global.BusinessException`·`global.ErrorCode`·Spring·`awssdk` 만 쓴다.
- AGENTS.md 의 패키지 절에 `support/` 를 추가하고 `global` 설명을 "Spring 설정과 횡단 관심사"로
  고쳤다.

## 관련 (Related)

- [0013. 외부 시스템 연결은 `application` 이 소유한 포트 뒤에 둔다](0013-outbound-port-for-external-systems.md)
  — 부르는 쪽이 하나일 때의 규칙. 이 ADR 이 "둘 이상일 때"를 채운다
- [0001. 도메인 우선 패키지 구조](0001-domain-first-package-structure.md) — 최상위가 도메인이라는 전제
- [0016. 업로드 파일은 익명 읽기 + 만료 없는 주소로 연다](0016-public-upload-bucket-without-access-control.md)
  — 이 포트가 무엇을 하는지 정한 결정
