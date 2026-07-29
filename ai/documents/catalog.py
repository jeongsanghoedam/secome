"""
서류 카탈로그와 제목 정규화.

추천 API 는 이 카탈로그 안에서만 고르고, 생성 API 는 카탈로그 밖 제목도 받는다.
(유저가 서류 이름을 직접 입력할 수 있어서, 목록에 없다고 거절하지 않는다)
"""

# 맞춤형 템플릿 추천이 고를 수 있는 문서 목록.
# 이름을 LLM 자유 생성에 맡기면 프로젝트마다 표현이 달라져("기획서" vs "제품 요건 정의(PRD)")
# 실제 문서 템플릿에 매핑할 수 없다. 그래서 후보를 여기에 고정하고, 맞춤화는 설명 쪽에서만 한다.
DOCUMENT_TEMPLATE_CATALOG = [
    "프로젝트 기획서",
    "요구사항 명세서",
    "기능 명세서",
    "사용자 스토리 정의서",
    "UX/UI 설계서",
    "시스템 아키텍처 설계서",
    "API 명세서",
    "데이터베이스 설계서(ERD)",
    "테스트 계획서",
    "개발 일정 및 역할 분담표",
    "코딩 컨벤션 문서",
    "배포 및 운영 가이드",
    "보안·개인정보 처리 계획서",
    "위험 관리 계획서",
]

# 사전 회의록은 백엔드가 항상 포함시키는 필수 서류라 추천 카탈로그에는 넣지 않는다.
PRE_MEETING_MINUTES_TITLE = "사전 회의록"

# 서류별로 채워야 할 뼈대. 목차 없이 "알아서 잘 써줘"만 지시하면 결과가 들쭉날쭉해진다.
DOCUMENT_OUTLINES = {
    # 사전 회의록은 회의 정보를 받지 않는다. 아직 회의가 잡히기 전에 만드는 서류라
    # 회의 목적·식순까지 프로젝트 정보를 보고 '제안'하게 한다.
    PRE_MEETING_MINUTES_TITLE: "이 회의에서 정해야 할 목적과 의결 목표 제안 / 다룰 안건과 논점 / 시간 배분을 포함한 식순 제안 / 참석자가 미리 준비할 것 / 회의에서 결정이 필요한 사항",
    "프로젝트 기획서": "배경과 해결하려는 문제 / 목표와 성공 지표 / 타깃 사용자 / 핵심 가치 / MVP 범위와 제외 범위 / 일정 개요 / 주요 리스크",
    "요구사항 명세서": "기능 요구사항(ID·설명·우선순위·수용 기준을 표로) / 비기능 요구사항(성능·보안·가용성) / 제약 조건 / 전제와 가정",
    "기능 명세서": "기능별 입력·처리·출력 / 연결되는 화면과 API / 예외와 에러 처리 / 상태 전이 규칙",
    "사용자 스토리 정의서": "페르소나 정의 / '~로서 ~하고 싶다, ~하기 위해' 형식의 스토리 목록 / 스토리별 수용 기준(Given-When-Then) / 우선순위",
    "UX/UI 설계서": "정보 구조(IA) / 주요 화면 목록과 역할 / 화면 전환 흐름 / 화면별 와이어프레임 설명 / 공통 컴포넌트와 디자인 원칙 / 반응형·접근성 고려사항",
    "시스템 아키텍처 설계서": "전체 구성도(텍스트 다이어그램) / 컴포넌트별 책임 / 데이터 흐름 / 기술 스택과 선택 근거 / 배포 토폴로지 / 확장성과 장애 대응",
    "API 명세서": "공통 규약(인증 방식·에러 응답 포맷) / 엔드포인트 표(메서드·경로·설명·권한) / 주요 요청·응답 예시 JSON / 상태 코드 정의",
    "데이터베이스 설계서(ERD)": "엔터티 목록 / 테이블별 컬럼·타입·제약(표로) / 테이블 간 관계와 카디널리티 / 인덱스 전략 / 텍스트로 표현한 ERD",
    "테스트 계획서": "테스트 범위와 전략(단위·통합·E2E) / 테스트 환경 / 주요 시나리오와 기대 결과(표로) / 통과 기준 / 일정과 담당",
    "개발 일정 및 역할 분담표": "마일스톤 / 스프린트 단위 일정표 / 역할별 담당자와 업무 / 작업 간 의존성 / 리스크와 버퍼",
    "코딩 컨벤션 문서": "네이밍 규칙 / 디렉터리 구조 / 포맷팅과 린트 설정 / Git 브랜치·커밋 규칙 / 코드 리뷰 규칙과 PR 체크리스트",
    "배포 및 운영 가이드": "환경 구성(로컬·개발·운영) / 빌드와 배포 절차 / 환경 변수 목록 / 모니터링과 로그 / 장애 대응 런북 / 롤백 절차",
    "보안·개인정보 처리 계획서": "수집 항목과 목적 / 보관 기간과 파기 절차 / 접근 통제와 권한 설계 / 전송·저장 암호화 / 로그 마스킹 / 법규 준수 체크리스트",
    "위험 관리 계획서": "위험 식별 표(위험·영향도·발생확률·대응 방안) / 기술 리스크 / 일정 리스크 / 외부 의존 리스크 / 완화 계획과 비상 계획 / 모니터링 지표",
}

# 카탈로그에 서류를 추가하고 목차를 빠뜨리면 에러 없이 일반 프롬프트로 폴백해 버린다.
# 품질만 조용히 떨어져서 알아채기 어려우므로 기동 시점에 막는다.
_missing_outlines = sorted(set(DOCUMENT_TEMPLATE_CATALOG) - set(DOCUMENT_OUTLINES))
if _missing_outlines:
    raise RuntimeError(f"DOCUMENT_OUTLINES 에 목차가 없는 카탈로그 항목이 있다: {_missing_outlines}")


def normalize_title(title: str) -> str:
    """띄어쓰기나 중점을 다르게 써도 같은 문서로 인식되게 한다."""
    return title.replace(" ", "").replace("·", "").replace("・", "").lower()


_CATALOG_BY_KEY = {normalize_title(t): t for t in DOCUMENT_TEMPLATE_CATALOG}
_PRE_MEETING_KEY = normalize_title(PRE_MEETING_MINUTES_TITLE)


def resolve_title(title: str) -> str:
    """
    서류 제목을 표준 표기로 바꾼다.

    아는 문서(사전 회의록 + 카탈로그 14종)는 카탈로그 표기로 통일해 전용 목차를 쓰고,
    모르는 제목은 유저가 적은 그대로 둔다. 빈 문자열이면 호출자가 422 로 거절한다.
    """
    stripped = (title or "").strip()
    key = normalize_title(stripped)
    if key == _PRE_MEETING_KEY:
        return PRE_MEETING_MINUTES_TITLE
    return _CATALOG_BY_KEY.get(key, stripped)


def resolve_catalog_title(title: str):
    """카탈로그 안의 제목만 표준 표기로 돌려준다. 밖이면 None. (추천 결과 검증용)"""
    return _CATALOG_BY_KEY.get(normalize_title(str(title or "")))


def resolve_sibling_titles(titles, self_title: str) -> list:
    """함께 만들어지는 서류 제목을 표준 표기로 맞추고, 자기 자신과 중복·빈 값을 뺀다."""
    self_key = normalize_title(self_title)
    peers = {}
    for raw in titles or []:
        resolved = resolve_title(raw)
        key = normalize_title(resolved)
        if resolved and key != self_key:
            peers[key] = resolved
    return list(peers.values())
