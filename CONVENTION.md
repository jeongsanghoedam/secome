# 프로젝트 커밋 & 브랜치 컨벤션

본 문서는 **S15P11E105 (새코미)** 프로젝트의 Git 브랜치 규칙, 커밋 메시지 컨벤션 및 Jira 스마트 커밋 가이드입니다.

---

## 🌿 1. 브랜치 명명 규칙 (Branch Convention)

```text
{feature | fix | refactor | test | ci | docs}/what-to-do-{JIRA_ISSUE_ID}
```

### 브랜치 타입 및 예시
| 타입 | 설명 | 예시 |
| :--- | :--- | :--- |
| **`feature`** | 새로운 기능 개발 | `feature/login-S15P11E105-33` |
| **`fix`** | 버그 수정 | `fix/signup-error-S15P11E105-42` |
| **`refactor`** | 코드 구조 및 성능 개선 | `refactor/user-service-S15P11E105-55` |
| **`test`** | 테스트 코드 작성 및 수정 | `test/auth-api-S15P11E105-60` |
| **`ci`** | CI/CD 파이프라인 및 빌드 설정 | `ci/deploy-script-S15P11E105-12` |
| **`docs`** | 문서 작성 및 수정 | `docs/convention-update-S15P11E105-1` |

---

## 📌 2. 커밋 메시지 구조 & 작성 방법

첫 줄은 **`<type>: <subject>`** 형태로 간결하게 작성하고, 본문에 **Jira 이슈 키 및 스마트 커밋 태그**를 작성합니다.

### 커밋 형식
```text
<type>: <subject>

<Jira 이슈 키> #<명령어> [댓글 내용 또는 소요 시간]
```

### 쉬운 커밋 작성 예시
```text
feat: 로그인 기능 구현

S15P11E105-33 #in-progress #comment 카카오 로그인 연동 완료
```

```text
fix: 토큰 만료 시 재발급 오류 수정

S15P11E105-42 #done #time 1h
```

---

## 🏷️ 3. 커밋 타입 (Type)

| 타입 | 설명 | 예시 |
| :--- | :--- | :--- |
| **`feat`** | 새로운 기능 추가 | `feat: 회원가입 API 구현` |
| **`fix`** | 버그 수정 | `fix: 프로필 이미지 업로드 오류 수정` |
| **`docs`** | 문서 수정 (README, CONVENTION 등) | `docs: CONVENTION.md 브랜치 규칙 추가` |
| **`style`** | 코드 포맷팅, 세미콜론 누락 등 (로직 변경 없음) | `style: 들여쓰기 및 코드 정돈` |
| **`refactor`** | 코드 리팩토링 (기능 변경 없이 구조/성능 개선) | `refactor: 로그인 로직 분리` |
| **`test`** | 테스트 코드 추가 및 수정 | `test: 회원가입 단위 테스트 작성` |
| **`chore`** | 빌드 업무, 패키지 설정, 기타 잡다한 설정 | `chore: lodash 패키지 추가` |

---

## 🎯 4. Jira 스마트 커밋 (Smart Commits)

### 기본 문법 (커밋 본문에 작성)
```text
<Jira 이슈 키> #<명령어> [댓글 내용 또는 소요 시간]
```
* `#done`, `#in-progress` 등 상태 변경 명령어는 뒤에 파라미터 없이 단독으로 사용 가능합니다.
* 한 줄에 여러 명령어(예: `S15P11E105-33 #done #time 1h #comment 작업 완료`)를 함께 사용할 수 있습니다.

### 주요 명령어
| 구분 | 명령어 | 설명 | 예시 |
| :--- | :--- | :--- | :--- |
| **상태 변경** | `#done`, `#in-progress`, `#to-do` | Jira 이슈 카드의 워크플로 상태 변경 | `S15P11E105-33 #done` |
| **댓글 작성** | `#comment <내용>` | Jira 이슈 카드에 댓글 기록 | `S15P11E105-33 #comment 작업 완료` |
| **시간 기록** | `#time <시간>` | 작업 소요 시간 기록 (`1h`, `30m` 등) | `S15P11E105-33 #time 1h 30m` |

---

## 💡 5. 주의사항

1. **Git/Jira 이메일 일치**: `git config user.email`과 Jira 계정 이메일이 같아야 스마트 커밋이 정상 기록됩니다.
2. **스프린트 마감**: 개별 이슈 `#done` 처리는 자동 반영되나, **전체 스프린트 종료**는 관리자가 Jira 보드에서 수동으로 마감합니다.

---

## 🔗 참고 링크
* [Udacity Git Style Guide](https://udacity.github.io/git-styleguide/)
* [Atlassian Smart Commits Documentation](https://support.atlassian.com/jira-software-cloud/docs/use-smart-commits/)

