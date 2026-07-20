# 프로젝트 커밋 컨벤션

본 문서는 **S15P11E105 (새코미)** 프로젝트의 Git 커밋 메시지 컨벤션 및 Jira 스마트 커밋(Smart Commits) 가이드입니다.

---

## 📌 1. 커밋 메시지 구조

커밋 헤더(첫 줄)에는 [Udacity Git Style Guide](https://udacity.github.io/git-styleguide/)를 적용하고, **커밋 바디(본문/하단)**에 Jira 이슈 번호 및 스마트 커밋 명령어를 작성합니다.

```text
<type>: <subject>

<Jira 이슈 키> #<명령어> [메시지/시간]
```

### 작성 예시
```bash
git commit -m "feat: 로그인 기능 구현 완료" -m "S15P11E105-33 #done #time 1h 30m"
```

---

## 🏷️ 2. 커밋 타입 (Type)

| 타입 | 설명 |
| :--- | :--- |
| **`feat`** | 새로운 기능 추가 |
| **`fix`** | 버그 수정 |
| **`docs`** | 문서 수정 (README, CONVENTION 등) |
| **`style`** | 코드 포맷팅, 세미콜론 누락 등 (로직 변경 없음) |
| **`refactor`** | 코드 리팩토링 (기능 변경 없이 구조/성능 개선) |
| **`test`** | 테스트 코드 추가 및 수정 |
| **`chore`** | 빌드 업무, 패키지 설정, 기타 기타 잡다한 설정 |

---

## 🎯 3. Jira 스마트 커밋 (Smart Commits)

### 기본 문법 (커밋 바디에 작성)
$$\text{<Jira 이슈 키>} \quad \text{#<명령어>} \quad \text{[메시지 또는 시간]}$$

### 주요 사용 예시

| 구분 | 명령어 예시 | 커밋 명령 예시 |
| :--- | :--- | :--- |
| **상태 변경** | `#done`, `#in-progress` | `git commit -m "feat: 로그인 완료" -m "S15P11E105-33 #done"` |
| **댓글 작성** | `#comment <내용>` | `git commit -m "fix: 예외 처리 추가" -m "S15P11E105-33 #comment 로직 보완"` |
| **시간 기록** | `#time <시간>` | `git commit -m "style: UI 디자인 수정" -m "S15P11E105-33 #time 1h 30m"` |
| **복합 사용** | 다중 명령어 조합 | `git commit -m "test: 유닛 테스트 추가" -m "S15P11E105-33 #done #time 2h #comment 테스트 완료"` |

---

## 💡 4. 주의사항 & 브랜치 규칙

1. **Git/Jira 이메일 일치**: `git config user.email`과 Jira 계정 이메일이 같아야 스마트 커밋이 정상 기록됩니다.
2. **스프린트 마감**: 개별 이슈 `#done` 처리는 자동 반영되나, **전체 스프린트 종료**는 관리자가 Jira 보드에서 수동으로 마감합니다.
3. **브랜치 명명 규칙**: `type/S15P11E105-이슈번호-기능명` (예: `feat/S15P11E105-33-login`, `chore/gitignore-zone-identifier`)

---

## 🔗 참고 링크
* [Udacity Git Style Guide](https://udacity.github.io/git-styleguide/)
* [Atlassian Smart Commits Documentation](https://support.atlassian.com/jira-software-cloud/docs/use-smart-commits/)
