# Frontend Design Rules

모든 UI 작업에서 이 디자인 시스템을 따른다. Notion 컬러 패턴 기반 라이트 테마 협업툴.

## Theme tokens (`globals.css` → `@theme`)

| Token | Value | 쓰임새 |
|---|---|---|
| `--color-bg-primary` | `#FFFFFF` | 메인 배경 |
| `--color-bg-secondary` | `#F7F7F5` | 사이드바·패널 배경 |
| `--color-bg-tertiary` | `#EFEFED` | 앱 기본 배경 |
| `--color-bg-hover` | `#EFEFED` | hover 상태 |
| `--color-bg-active` | `#E8E8E5` | active / 선택된 항목 |
| `--color-border` | `#E9E9E7` | 구분선·테두리 |
| `--color-text-primary` | `#1A1A1A` | 본문 |
| `--color-text-secondary` | `#6B6B6B` | 보조 텍스트 |
| `--color-text-muted` | `#ABABAB` | placeholder |
| `--color-success` | `#2FA84F` | 성공·온라인 |
| `--color-warning` | `#F5A623` | 경고·자리비움 |
| `--color-error` | `#E74C3C` | 오류·방해금지 |
| `--color-btn-primary` | `#1A1A1A` | 기본 버튼 배경 |
| `--color-btn-primary-text` | `#FFFFFF` | 기본 버튼 텍스트 |
| `--color-btn-secondary` | `#F7F7F5` | 보조 버튼 배경 |
| `--color-btn-secondary-hover` | `#EFEFED` | 보조 버튼 hover |
| `--color-btn-secondary-text` | `#1A1A1A` | 보조 버튼 텍스트 |
| `--color-btn-danger` | `#E74C3C` | 경고 버튼 배경 |
| `--color-btn-danger-text` | `#FFFFFF` | 경고 버튼 텍스트 |
| `--color-btn-outline` | `#E9E9E7` | 아웃라인 테두리 |

### 회의 방 전용 (다크 표면 예외)

회의 방은 라이트 chrome + 다크 영상 타일의 하이브리드다. 영상 대비를 지키기 위한 **유일한 다크 예외**이며,
아래 토큰은 회의 방 스테이지(`meetings/[meetingId]/components/*`) 안에서만 쓴다.

| Token | Value | 쓰임새 |
|---|---|---|
| `--color-stage-tile` | `#1E1E1E` | 참가자 타일 배경 |
| `--color-stage-tile-empty` | `#3A3A3A` | 카메라 off 아바타 배경 |
| `--color-stage-video` | `#000000` | 화면 공유 letterbox |
| `--color-stage-overlay` | `rgba(0,0,0,.6)` | 타일 위 라벨 배경 |
| `--color-stage-on-dark` | `#FFFFFF` | 타일 위 텍스트 |
| `--color-stage-on-dark-muted` | `rgba(255,255,255,.6)` | 타일 위 보조 텍스트 |

## Typography

각 단계는 반드시 아래 유틸리티 클래스로 쓴다. `text-[12px]` 같은 **임의 px 값 금지** —
스케일을 우회해 화면마다 크기가 미묘하게 어긋나고, px 고정이라 브라우저 폰트 확대 설정도 무시한다.
(rem 기반 유틸은 사용자 설정을 따라 커진다)

| 단계 | 크기 / 굵기 | 유틸리티 | 쓰임새 |
|---|---|---|---|
| **H1** | 24px / 700 | `text-2xl` | 페이지 제목 |
| **H2** | 18px / 600 | `text-lg` | 섹션 제목 |
| **H3** | 15px / 600 | `text-h3` (커스텀 토큰) | 패널·다이얼로그 제목 |
| **Body** | 14px / 400 | `text-sm` | 본문, 메뉴·리스트 항목, 입력창 |
| **Caption** | 12px / 400 | `text-xs` | 도움말, 타임스탬프, 배지, 메타 정보 |
| **Code** | 13px | `--font-mono` (Fira Code / JetBrains Mono) | 코드 블록 전용 |

- **하한 12px.** 10·11px 은 어떤 용도로도 쓰지 않는다 — 가독성 민원의 근원이었다.
- **사이드바도 본문과 같은 스케일을 쓴다.** 내비게이션 라벨·사용자 이름은 Body(`text-sm`),
  그룹 제목·이메일·메타는 Caption(`text-xs`). 보조 영역이라고 한 단계 줄이지 않는다 —
  위계는 크기 대신 색(`text-secondary`/`muted`)·대문자·자간으로 만든다.
- Caption 을 더 줄이고 싶다는 충동은 대개 밀도 문제다. 크기가 아니라 여백(spacing)으로 푼다.
- 예외는 문서 에디터의 A4 지면 제목(40px) 하나뿐이다 — 인쇄물 조판이라 UI 스케일 밖이다.
- Font: `Pretendard Variable` — `--font-sans`. 한글·영문을 한 벌로 커버하는 게 선정 이유다.
  `pretendard` npm 패키지를 self-host 하며, dynamic subset(92 청크)이라 필요한 unicode-range만 내려받는다.
  코드 블록만 `--font-mono` 예외이고, 그 밖의 모든 텍스트는 `--font-sans` 를 쓴다.

## Spacing

Base 4px. 쓰는 단위: 4·8·12·16·20·24·32px (`--spacing-1` ~ `--spacing-8`).

## Border radius

- Small (inputs, tags): `--radius-sm` = 6px
- Card: `--radius-md` = 8px
- Dialog: `--radius-lg` = 12px
- Pill / badge: `--radius-full` = 9999px

## Shadow

카드·드롭다운: `--shadow-card` = `0 1px 4px rgba(0,0,0,0.08)`

## Rules

1. **다크 모드 없음.** 라이트 전용 테마. `dark:` prefix 쓰지 않는다.
2. **하드코딩 금지.** 색상·간격·글자 크기 등 임의 값 대신 반드시 위 token·유틸리티를 사용한다.
3. **Tailwind 유틸리티 우선.** 컴포넌트 단위 인라인 스타일 금지.
4. **플랫(Flat) & 미니멀 디자인 (Notion 스타일).** shadcn/ui 스타일의 짙은 테두리와 강한 그림자를 지양한다. 선은 최소화하고 배경색(`bg-secondary` 등)으로 구역을 나눈다. Alert(Callout), Badge(Tag) 등은 테두리 없이 부드러운 배경색을 사용한다.
5. **버튼 및 강조색 통일.** 버튼은 `globals.css`에 정의된 버튼 전용 변수(`--color-btn-...`)를 Tailwind 클래스 형태로 변환하여 사용한다. (예: `--color-btn-primary`는 `bg-btn-primary` 또는 `text-btn-primary` 형태로 사용)
6. **텍스트 계층 3단.** primary → secondary → muted 순으로만 쓴다. 임의 gray 쓰지 않는다.
7. **아이콘 라이브러리.** 아이콘을 사용할 때는 반드시 `lucide-react` (Lucide 아이콘)만 사용한다.

# Architecture & State Management Rules

1. **공용 컴포넌트 활용 원칙 (Common Components)**
   - UI를 개발할 때 가장 먼저 `@/components/common`에 이미 존재하는 컴포넌트(`Button`, `Toast`, `Loader` 등)를 확인하고 우선적으로 사용한다.
   - **다이얼로그(Dialog) 작성 컨벤션:**
     - 컴파운드 컴포넌트 패턴(`<Dialog>`, `<Dialog.Header>`, `<Dialog.Body>`, `<Dialog.Footer>`)을 엄격하게 따른다.
     - 다이얼로그 내부 폼과 UI는 페이지 컴포넌트 내부에 인라인으로 선언하지 않고, 별도의 파일(예: `components/SomeDialog.tsx`)로 모듈화하여 관리한다.

2. **API 및 서버 상태 관리 (TanStack Query)**
   - **API 호출:** 모든 서버 통신은 `fetch`나 `axios`를 직접 쓰지 않고 사전 설정된 `@/lib/api`의 인스턴스(`api.get`, `api.post` 등)를 사용한다.
   - **데이터 패칭 및 캐싱 (`useQuery`):**
     - GET 요청 등 데이터를 불러올 때는 항상 `useQuery`를 사용하여 캐싱의 이점을 활용한다.
     - 컴포넌트 내부에서 수동으로 `useEffect`와 `useState`를 조합해 데이터를 패칭하는 안티 패턴을 피한다.
   - **사이드 이펙트 (`useMutation`):**
     - POST, PUT, DELETE 등 데이터를 변경할 때는 `useMutation`을 사용한다.
     - 데이터 변경 성공(`onSuccess`) 시 반드시 `queryClient.invalidateQueries`를 활용해 관련된 캐시를 무효화하고 최신 상태로 동기화한다.

3. **클라이언트 전역 상태 관리 (Zustand)**
   - **서버 상태 vs 클라이언트 상태 분리:**
     - DB에서 가져오는 데이터나 서버와 동기화가 필요한 데이터는 **TanStack Query**가 전담한다.
     - **Zustand는 꼭 필요한 경우(TanStack Query만으로 처리가 불가능하거나 부적절한 경우)에만 제한적으로 사용한다.**
     - UI 상태(예: 다이얼로그 열림/닫힘 상태, 토스트 알림 등)와 순수 클라이언트 단기 전역 상태만 Zustand로 관리한다.
   - **Zustand 스토어 작성 패턴:**
     - 관심사별로 스토어를 분리하여 작성하고, 명확한 액션(함수)을 포함하여 상태 변경 로직을 캡슐화한다. (예: 현재 구현된 `useDialogStore` 패턴 참고)

## AI 에게

- 위 규칙과 어긋나는 코드를 발견하면 **고치기 전에 알린다.** 규칙이 틀렸을 수도 있다.
- 기존 파일에 이미 있는 패턴을 먼저 찾는다. 비슷한 걸 새로 만들지 않는다.
