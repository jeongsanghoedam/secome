import asyncio
import httpx
import json
import logging
from fastapi import HTTPException
from core.config import (
    GMS_KEY, GMS_CHAT_URL,
    CHAT_MODEL, SUMMARY_MODEL,
    CHAT_MAX_TOKENS, CHAT_TEMPERATURE,
)
from services import db_queries, rag_service
from services.db_queries import AuthorizationError

logger = logging.getLogger("ai_service")

# get_member_info(이메일 등 개인정보 조회) 도구는 개인정보 보호를 위해 제거함.
TOOLS_SCHEMA = [
    {
        "type": "function",
        "function": {
            "name": "get_project_details",
            "description": "프로젝트 기본 정보 및 소속 멤버, 인터뷰 답변을 조회합니다.",
            "parameters": {
                "type": "object",
                "properties": {
                    "project_id": {"type": "integer", "description": "프로젝트 고유 ID"}
                },
                "required": ["project_id"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "get_meeting_info",
            "description": "특정 회의의 기본 정보 및 세부 식순(Session), 목표 정보를 종합 조회합니다.",
            "parameters": {
                "type": "object",
                "properties": {
                    "meeting_id": {"type": "integer", "description": "회의 고유 ID"}
                },
                "required": ["meeting_id"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "search_documents",
            "description": "특정 프로젝트 내 사내 문서(기획서 등) 중 키워드가 포함된 문서를 검색하여 목록(ID, 제목, 분류)을 반환합니다. 본문은 포함되지 않으며, 본문이 필요하면 get_document_content를 사용하세요.",
            "parameters": {
                "type": "object",
                "properties": {
                    "project_id": {"type": "integer", "description": "프로젝트 고유 ID"},
                    "keyword": {"type": "string", "description": "검색할 키워드"}
                },
                "required": ["project_id", "keyword"]
            }
        }
    },
    {
        "type": "function",
        "function": {
            "name": "get_document_content",
            "description": "특정 문서(UUID)의 전체 내용을 가져옵니다. search_documents로 알아낸 문서의 본문을 상세히 읽어볼 때 사용합니다.",
            "parameters": {
                "type": "object",
                "properties": {
                    "document_id": {"type": "string", "description": "문서의 고유 UUID 문자열"}
                },
                "required": ["document_id"]
            }
        }
    }
]

AVAILABLE_TOOLS = {
    "get_project_details": db_queries.get_project_details,
    "get_meeting_info": db_queries.get_meeting_info,
    "search_documents": db_queries.search_documents,
    "get_document_content": db_queries.get_document_content,
}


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


def _normalize_title(title: str) -> str:
    """LLM이 띄어쓰기나 중점을 다르게 써도 같은 문서로 인식되게 한다."""
    return title.replace(" ", "").replace("·", "").replace("・", "").lower()


_TEMPLATE_CATALOG_BY_KEY = {_normalize_title(t): t for t in DOCUMENT_TEMPLATE_CATALOG}

# 사전 회의록은 백엔드가 항상 포함시키는 필수 서류라 추천 카탈로그에는 넣지 않는다.
PRE_MEETING_MINUTES_TITLE = "사전 회의록"

# 서류별로 채워야 할 뼈대. 한 프롬프트로 전부 처리하면 "알아서 잘 써줘" 이상을
# 지시할 수 없어서, 문서 종류마다 목차를 따로 준다.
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

# gpt-5 동시 호출 상한. 서류를 많이 고르면 GMS 쪽에 한꺼번에 몰린다.
PRE_GENERATE_CONCURRENCY = 5


def _resolve_document_title(title: str) -> str:
    """
    서류 제목을 표준 표기로 바꾼다.

    아는 문서(사전 회의록 + 카탈로그 14종)는 카탈로그 표기로 통일해 전용 목차를 쓰고,
    모르는 제목은 유저가 적은 그대로 둔다. 유저가 문서 이름을 직접 입력할 수 있어서
    목록에 없다고 거절하지 않는다 — 목차 없이 LLM 이 스스로 구성해 만든다.
    """
    stripped = (title or "").strip()
    key = _normalize_title(stripped)
    if key == _normalize_title(PRE_MEETING_MINUTES_TITLE):
        return PRE_MEETING_MINUTES_TITLE
    return _TEMPLATE_CATALOG_BY_KEY.get(key, stripped)


def _parse_json_object(raw: str) -> dict:
    """LLM 응답에서 JSON 객체를 꺼낸다. json_object 모드가 아니면 ```json 펜스가 붙어 올 수 있다."""
    text = (raw or "").strip()
    if text.startswith("```"):
        # ```json ... ``` 형태에서 가운데 블록만 남긴다.
        text = text.split("```")[1] if text.count("```") >= 2 else text.strip("`")
        if text.startswith("json"):
            text = text[4:]
        text = text.strip()

    parsed = json.loads(text)
    if not isinstance(parsed, dict):
        raise ValueError("JSON 객체가 아님")
    return parsed


def _clean_template_list(items) -> list:
    """
    LLM이 준 템플릿 배열을 정리한다.
    카탈로그에 없는 제목은 버리고, 있는 제목은 카탈로그의 표기로 통일한다.
    """
    if not isinstance(items, list):
        return []

    cleaned = []
    seen = set()
    for item in items:
        if not isinstance(item, dict):
            continue

        key = _normalize_title(str(item.get("title") or ""))
        canonical = _TEMPLATE_CATALOG_BY_KEY.get(key)
        if canonical is None:
            logger.warning("카탈로그에 없는 템플릿 제목이라 제외: %r", item.get("title"))
            continue
        if canonical in seen:
            continue

        seen.add(canonical)
        cleaned.append({"title": canonical, "description": str(item.get("description") or "").strip()})
    return cleaned


class AIService:
    _instance = None

    def __new__(cls):
        # 싱글톤 패턴 유지
        if cls._instance is None:
            cls._instance = super(AIService, cls).__new__(cls)
            cls._instance._initialize()
        return cls._instance

    def _initialize(self):
        self.chat_url = GMS_CHAT_URL
        self.headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {GMS_KEY}",
        }
        print("✅ GMS API(외부 LLM) 비동기 통신 준비 완료!")

    # ---------------------------------------------------------
    # 저수준 LLM 호출 헬퍼
    # ---------------------------------------------------------

    async def _call_summary_model(self, developer_prompt: str, user_prompt: str, json_mode: bool = False) -> str:
        """
        회의 후 요약/문서 생성용 Heavy 모델(gpt-5) 호출.
        gpt-5는 'developer' 역할을 쓰고 max_tokens/temperature를 받지 않는다.

        json_mode=True면 응답을 JSON 객체로 강제한다. (프롬프트에도 형식을 명시해야 한다)
        """
        payload = {
            "model": SUMMARY_MODEL,
            "messages": [
                {"role": "developer", "content": developer_prompt},
                {"role": "user", "content": user_prompt},
            ],
        }
        if json_mode:
            payload["response_format"] = {"type": "json_object"}
        # gpt-5 추론은 지연이 길 수 있어 타임아웃을 넉넉히 둔다.
        async with httpx.AsyncClient(timeout=180.0) as client:
            try:
                resp = await client.post(self.chat_url, headers=self.headers, json=payload)
                resp.raise_for_status()
                data = resp.json()
            except Exception:
                logger.exception("GMS API(gpt-5) 호출 오류")
                raise HTTPException(status_code=502, detail="AI 요약 생성 중 오류가 발생했습니다.")

        choices = data.get("choices") or []
        if not choices:
            raise HTTPException(status_code=502, detail="AI 응답이 비어 있습니다.")
        return choices[0].get("message", {}).get("content", "") or ""

    # ---------------------------------------------------------
    # 회의 비서 (Light: gpt-4.1-nano)
    #   - 실시간 식순 즉시 요약
    # ---------------------------------------------------------

    async def generate_section_summary(self, data: 'SectionSummaryRequest') -> dict:
        print(f"✂️ [식순 즉시요약(nano) 시작] 식순 제목: {data.sectionTitle}")

        prompt = f"다음은 '{data.sectionTitle}' 식순에서 진행된 대화 내용(STT)이야. 핵심 내용과 결정 사항을 1~2문장으로 간결하게 요약해 줘.\n\n"
        for t in data.transcripts:
            prompt += f"[{t.spokenAt}] {t.speaker}: {t.content}\n"

        result = await self.generate_agentic_chat_completion(
            user_prompt="대화 내용을 요약해 줘.", context=prompt, output_format="text"
        )
        return {"summary": result.get("summary")}

    # ---------------------------------------------------------
    # 회의 비서 (Heavy: gpt-5)
    #   - 사전 회의록, 최종 회의록, 요약 사후 교정
    # ---------------------------------------------------------

    async def generate_pre_meeting_documents(self, data: 'PreMeetingGenerateRequest') -> dict:
        """
        회의 전에 준비할 서류들을 한 번에 만든다.

        서류 한 건당 LLM 을 따로 호출한다. 한 응답에 여러 서류를 몰아 넣으면 모델이
        출력 분량을 스스로 배분해 뒤쪽 서류가 목차만 남은 껍데기가 되기 때문이다.
        호출은 병렬이라 전체 소요 시간은 가장 느린 한 건에 수렴한다.
        """
        if not data.documents:
            raise HTTPException(status_code=422, detail="생성할 서류가 없습니다.")

        resolved = [
            (index, doc, _resolve_document_title(doc.title))
            for index, doc in enumerate(data.documents)
        ]
        blank = [str(index) for index, _, canonical in resolved if not canonical]
        if blank:
            raise HTTPException(
                status_code=422,
                detail=f"서류 제목이 비어 있습니다: index {', '.join(blank)}",
            )

        titles = [canonical for _, _, canonical in resolved]
        # 표기가 달라도("UX/UI 설계서" vs "UX / UI 설계서") 정규화하면 같은 서류다.
        # 카탈로그 밖 제목은 표준 표기로 통일되지 않으므로 정규화 키로 비교해야 한다.
        keys = [_normalize_title(t) for t in titles]
        duplicates = [titles[i] for i, key in enumerate(keys) if key in keys[:i]]
        if duplicates:
            raise HTTPException(
                status_code=422,
                detail=f"같은 서류가 여러 번 요청됐습니다: {', '.join(dict.fromkeys(duplicates))}",
            )

        print(f"📝 [사전 서류 생성(gpt-5) 시작] {len(titles)}건: {', '.join(titles)}")

        semaphore = asyncio.Semaphore(PRE_GENERATE_CONCURRENCY)

        async def generate(doc, canonical: str) -> str:
            async with semaphore:
                return await self._generate_one_document(doc, canonical, data, titles)

        results = await asyncio.gather(
            *(generate(doc, canonical) for _, doc, canonical in resolved),
            return_exceptions=True,
        )

        documents = []
        failed_indexes = []
        for (index, _, canonical), result in zip(resolved, results):
            if isinstance(result, BaseException) or not str(result or "").strip():
                logger.error("서류 생성 실패 (index=%d, %s): %s", index, canonical, result)
                failed_indexes.append(index)
                continue
            documents.append({
                "index": index,
                "title": canonical,
                "content": result,
            })

        print(f"✅ [사전 서류 생성 완료] 성공 {len(documents)}건 / 실패 {len(failed_indexes)}건")
        return {"documents": documents, "failedIndexes": failed_indexes}

    async def _generate_one_document(
        self,
        doc: 'PreMeetingDocumentInput',
        canonical: str,
        data: 'PreMeetingGenerateRequest',
        all_titles: list,
    ) -> str:
        """서류 한 건을 생성한다. 사전 회의록만 회의 정보를 쓰고, 나머지는 프로젝트 정보만 쓴다."""
        prompt = "[프로젝트 정보]\n"
        prompt += f"- 이름: {data.projectName}\n"
        if data.description:
            prompt += f"- 설명: {data.description}\n"
        if data.projectType:
            prompt += f"- 유형: {data.projectType}\n"
        if data.teamSize is not None:
            prompt += f"- 팀 규모: {data.teamSize}명\n"

        # 아는 서류면 큐레이션된 목차를 주고, 유저가 직접 적은 제목이면 목차를 스스로 세우게 한다.
        outline = DOCUMENT_OUTLINES.get(canonical)
        if canonical == PRE_MEETING_MINUTES_TITLE:
            intro = "참석자들이 첫 회의 전에 읽고 준비할 수 있는 '사전 회의록(가이드)'"
        else:
            intro = f"'{canonical}'"

        peers = [t for t in all_titles if t != canonical]

        prompt += f"\n위 정보를 바탕으로 {intro} 문서를 마크다운으로 작성해 줘.\n"
        if doc.description:
            prompt += f"이 문서에 담기로 한 내용: {doc.description}\n"
        if outline:
            prompt += f"\n[포함할 항목]\n{outline}\n"
        else:
            prompt += (
                f"\n[목차]\n'{canonical}' 라는 이름의 문서라면 일반적으로 어떤 항목이 들어가는지 "
                "먼저 스스로 정한 뒤 그 목차대로 작성할 것. "
                "이 프로젝트에서 그 문서가 실제로 쓰이려면 무엇이 적혀 있어야 하는지를 기준으로 판단할 것.\n"
            )
        if peers:
            prompt += (
                f"\n[함께 만들어지는 다른 서류]\n{', '.join(peers)}\n"
                "위 서류들이 맡을 내용까지 끌어와 쓰지 말고, 이 문서의 범위에만 집중할 것. "
                "다만 프로젝트 이름·기능 명칭·용어는 다른 서류와 어긋나지 않게 프로젝트 설명 그대로 쓸 것.\n"
            )
        prompt += (
            "\n규칙:\n"
            "- 이 프로젝트에 맞는 구체적인 내용으로 채울 것. 'TBD'나 '(내용 입력)' 같은 빈칸을 남기지 말 것.\n"
            "- 표로 정리하는 게 나은 항목은 마크다운 표를 쓸 것.\n"
            f"- 문서 최상단에 '# {canonical}' 제목을 넣을 것.\n"
        )

        developer = (
            "You are a helpful AI assistant for the 'Secome' project management tool. "
            "Answer in Korean. Please provide the output in markdown format."
        )
        return await self._call_summary_model(developer, prompt)

    async def revise_section_summary(self, data: 'SectionRevisionRequest') -> dict:
        print(f"🔄 [식순 요약 교정(gpt-5) 시작] 식순 제목: {data.sectionTitle}")

        prompt = f"다음은 회의의 최종 결정사항이 담긴 '최종 회의록'과, 과거에 작성되었던 '{data.sectionTitle}' 식순의 '기존 요약본'입니다.\n"
        prompt += "최종 회의록의 내용과 모순되지 않도록 기존 요약본을 교정(업데이트)해 줘. 교정된 내용만 간결하게 반환할 것.\n\n"
        prompt += f"[기존 요약본]\n{data.originalSectionSummary}\n\n"
        prompt += f"[최종 회의록]\n{data.finalMeetingSummary}\n"

        developer = "You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in text format."
        result = await self._call_summary_model(developer, prompt)
        return {"revisedSummary": result}

    async def generate_final_meeting_summary(self, data: 'FinalMeetingSummaryRequest') -> dict:
        print(f"📊 [최종 회의록 생성(gpt-5) 시작] 회의 제목: {data.meetingTitle}")

        prompt = f"다음은 방금 종료된 '{data.meetingTitle}' 회의의 정보와 전체 대화 기록이야. 이를 종합하여 완벽한 '최종 회의록(기획서)'을 마크다운으로 작성해 줘.\n\n"
        if data.purpose:
            prompt += f"- 회의 목적: {data.purpose}\n"
        if data.decisionGoal:
            prompt += f"- 의결 목표: {data.decisionGoal}\n"
        if data.sectionSummaries:
            prompt += "\n- 식순별 중간 요약:\n"
            for s in data.sectionSummaries:
                prompt += f"  * {s.title}: {s.summary}\n"
        if data.transcripts:
            prompt += "\n- 전체 대화 기록(STT):\n"
            for t in data.transcripts:
                prompt += f"  [{t.speaker}]: {t.content}\n"
        if data.referenceDocuments:
            prompt += "\n- 참고 문서:\n"
            for doc in data.referenceDocuments:
                prompt += f"  {doc}\n"

        developer = "You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in markdown format."
        result = await self._call_summary_model(developer, prompt)
        return {"finalSummary": result}

    # ---------------------------------------------------------
    # RAG 기반 신규 기능 3종 (Heavy: gpt-5)
    #   1) 세션 종료 시 세션 요약 회의록
    #   2) 사전 맞춤형 회의 템플릿 추천
    #   3) 회의 종료 시 최종 회의록 + 문서 갱신안 (저장은 백엔드가 담당)
    # ---------------------------------------------------------

    async def generate_session_summary(self, data: 'SessionSummaryRequest') -> dict:
        """세션(식순) 종료 시: 해당 세션 STT + 사전 회의록 + RAG로 찾은 관련 문서를 종합해 세션 요약 회의록 생성."""
        print(f"🧩 [세션 요약 회의록(gpt-5+RAG) 시작] 세션: {data.sessionTitle}")

        transcript_text = "\n".join(
            f"[{t.spokenAt}] {t.speaker}: {t.content}" for t in data.transcripts
        )

        # RAG: 세션 주제/대화를 질의로 삼아 관련 프로젝트 문서를 검색
        rag_query = f"{data.meetingTitle} {data.sessionTitle}\n{transcript_text[:1500]}"
        chunks = await rag_service.retrieve_context(rag_query, data.projectId, data.memberId)
        rag_context = rag_service.format_context(chunks)

        prompt = f"'{data.meetingTitle}' 회의의 '{data.sessionTitle}' 세션이 종료되었습니다. "
        prompt += "아래 자료를 종합하여 이 세션의 '세션 요약 회의록'을 마크다운으로 작성해 줘. "
        prompt += "논의된 핵심, 결정 사항, 후속 작업(Action Item)을 구분해서 정리할 것.\n\n"
        if data.preMeetingMinutes:
            prompt += f"[사전 회의록]\n{data.preMeetingMinutes}\n\n"
        prompt += f"[세션 대화 기록(STT)]\n{transcript_text}\n\n"
        prompt += f"[RAG로 검색된 관련 프로젝트 문서]\n{rag_context}\n"

        developer = "You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in markdown format."
        result = await self._call_summary_model(developer, prompt)
        return {"sessionSummary": result}

    async def recommend_meeting_template(self, data: 'TemplateRecommendRequest') -> dict:
        """회의 사전: 유저 인풋 + RAG로 찾은 핵심 문서(요구사항/API 명세 등)를 참고해 맞춤형 회의 템플릿 추천."""
        print(f"🧭 [회의 템플릿 추천(gpt-5+RAG) 시작] 입력: {data.userInput[:40]}")

        chunks = await rag_service.retrieve_context(data.userInput, data.projectId, data.memberId)
        rag_context = rag_service.format_context(chunks)

        prompt = "사용자가 준비하려는 회의에 대한 입력과, RAG로 검색된 프로젝트 핵심 문서를 참고하여 "
        prompt += "이 회의에 딱 맞는 '맞춤형 회의 템플릿'을 마크다운으로 추천해 줘. "
        prompt += "추천에는 (1) 회의 목적/의결 목표 초안, (2) 시간 배분이 포함된 식순 제안, "
        prompt += "(3) 각 식순에서 참고하면 좋은 문서, (4) 미리 준비할 안건/질문을 포함할 것.\n\n"
        prompt += f"[사용자 입력]\n{data.userInput}\n\n"
        prompt += f"[RAG로 검색된 핵심 문서(요구사항/API 명세 등)]\n{rag_context}\n"

        developer = "You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in markdown format."
        result = await self._call_summary_model(developer, prompt)
        return {"recommendedTemplate": result}

    async def finalize_meeting(self, data: 'MeetingFinalizeRequest') -> dict:
        """
        회의 종료: 최종 STT + 세션 요약 + RAG 문서를 종합해
        (1) 최종 회의록과 (2) 관련 핵심 문서 갱신안을 생성해 반환한다.
        실제 저장(문서 갱신/회의록 저장)은 백엔드가 담당한다.
        """
        print(f"🏁 [회의 종료 최종 처리(gpt-5+RAG) 시작] 회의: {data.meetingTitle}")

        transcript_text = "\n".join(
            f"[{t.spokenAt}] {t.speaker}: {t.content}" for t in data.transcripts
        )
        section_text = "\n".join(f"* {s.title}: {s.summary}" for s in data.sectionSummaries)

        rag_query = f"{data.meetingTitle}\n{section_text}\n{transcript_text[:1500]}"
        chunks = await rag_service.retrieve_context(rag_query, data.projectId, data.memberId)
        rag_context = rag_service.format_context(chunks)

        prompt = f"'{data.meetingTitle}' 회의가 종료되었습니다. 아래 자료를 종합하여 두 가지 결과물을 만들어 줘.\n"
        prompt += "1) '최종 회의록': 완성된 기획서 형태의 마크다운 회의록.\n"
        prompt += "2) '문서 갱신 제안': RAG로 검색된 기존 핵심 문서들 중 이번 회의 결정으로 바뀌어야 할 부분을 "
        prompt += "문서별로 '무엇을 어떻게 고쳐야 하는지' 마크다운으로 제안.\n"
        prompt += "반드시 아래 형식으로 두 섹션을 명확히 구분해서 출력할 것:\n"
        prompt += "## 최종 회의록\n...\n\n## 문서 갱신 제안\n...\n\n"
        if data.sectionSummaries:
            prompt += f"[식순별 요약]\n{section_text}\n\n"
        prompt += f"[전체 대화 기록(STT)]\n{transcript_text}\n\n"
        prompt += f"[RAG로 검색된 기존 핵심 문서]\n{rag_context}\n"

        developer = "You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in markdown format."
        result = await self._call_summary_model(developer, prompt)
        return {
            "meetingTitle": data.meetingTitle,
            "result": result,
            "referencedDocuments": [
                {"title": c["title"], "category": c["category"]} for c in chunks
            ],
        }

    # ---------------------------------------------------------
    # 맞춤형 템플릿 추천 (Heavy: gpt-5, RAG 미사용)
    #   프로젝트 생성 시점 기능이라 참고할 기존 문서가 아직 없다.
    # ---------------------------------------------------------

    async def recommend_document_templates(self, data: 'DocumentTemplateRecommendRequest') -> dict:
        """프로젝트 개요(이름/설명/유형/팀 규모)만 보고 필요한 문서 템플릿을 추천한다."""
        print(f"📑 [맞춤형 템플릿 추천(gpt-5) 시작] 프로젝트: {data.projectName}")

        prompt = "다음 프로젝트를 이제 막 시작하는 팀이 어떤 문서를 만들어야 할지 추천해 줘.\n\n"
        prompt += f"- 프로젝트 이름: {data.projectName}\n"
        if data.description:
            prompt += f"- 프로젝트 설명: {data.description}\n"
        if data.projectType:
            prompt += f"- 프로젝트 유형: {data.projectType}\n"
        if data.teamSize is not None:
            prompt += f"- 팀 규모: {data.teamSize}명\n"
        catalog = "\n".join(f"- {name}" for name in DOCUMENT_TEMPLATE_CATALOG)
        prompt += (
            f"\n고를 수 있는 문서는 아래 목록뿐이다.\n{catalog}\n\n"
            "이 중에서 두 그룹으로 나눠 고를 것.\n"
            "1) recommendedTemplates: 이 프로젝트라면 반드시 만들어야 하는 핵심 문서 3~5개.\n"
            "2) additionalTemplates: 필수는 아니지만 추가하면 좋은 문서 3~5개.\n\n"
            "규칙:\n"
            "- title은 위 목록의 이름을 한 글자도 바꾸지 말고 그대로 쓸 것. "
            "목록에 없는 문서는 절대 만들어내지 말 것.\n"
            "- 같은 문서를 두 그룹에 중복해서 넣지 말 것.\n"
            "- description은 '이 프로젝트에서 이 문서에 무엇을 적어야 하는지'를 "
            "프로젝트 설명·유형·팀 규모에 맞춰 구체적으로 쓰되, "
            "반드시 한 문장, 공백 포함 60자 이내로 끊을 것. 일반론을 쓰지 말 것.\n"
            "- 어떤 문서를 고를지는 프로젝트에 맞게 판단할 것. "
            "(팀이 작으면 문서를 줄이고, 크거나 복잡하면 협업용 문서를 더할 것)\n\n"
            "아래 JSON 형식으로만 답할 것:\n"
            '{"recommendedTemplates": [{"title": "...", "description": "..."}], '
            '"additionalTemplates": [{"title": "...", "description": "..."}]}\n'
        )

        developer = (
            "You are a helpful AI assistant for the 'Secome' project management tool. "
            "Answer in Korean. Respond with a single JSON object and nothing else."
        )
        raw = await self._call_summary_model(developer, prompt, json_mode=True)

        try:
            parsed = _parse_json_object(raw)
        except (json.JSONDecodeError, TypeError, ValueError, IndexError):
            logger.error("템플릿 추천 JSON 파싱 실패: %r", (raw or "")[:500])
            raise HTTPException(status_code=502, detail="AI 템플릿 추천 결과를 해석하지 못했습니다.")

        recommended = _clean_template_list(parsed.get("recommendedTemplates"))
        # 모델이 양쪽에 같은 문서를 넣는 경우가 있어 추가 목록에서 걷어낸다.
        # 제목은 이미 카탈로그 표기로 통일돼 있어 그대로 비교하면 된다.
        seen = {t["title"] for t in recommended}
        additional = [
            t for t in _clean_template_list(parsed.get("additionalTemplates"))
            if t["title"] not in seen
        ]

        print(f"✅ [맞춤형 템플릿 추천 완료] 추천 {len(recommended)}개 / 추가 {len(additional)}개")
        return {"recommendedTemplates": recommended, "additionalTemplates": additional}

    # ---------------------------------------------------------
    # 에이전트 루프 로직 (실시간 챗봇, Function Calling 연동 - Light: gpt-4.1-nano)
    # ---------------------------------------------------------

    async def generate_agentic_chat_completion(
        self,
        user_prompt: str,
        context: str = "",
        output_format: str = "text",
        member_id: int = None,
        project_id: int = None,
    ) -> dict:
        """
        도구 사용(Function Calling)을 포함한 비동기 Agentic RAG 질의응답. (gpt-4.1-nano)

        member_id와 project_id가 모두 주어졌을 때만 DB 조회 도구가 활성화된다.
        (인증되지 않은 요청/회의 요약 등 순수 생성 작업에서는 DB 도구를 노출하지 않는다.)
        모든 DB 도구는 요청자(member_id)의 프로젝트 멤버십을 강제 검증한다.
        """
        print(f"\n▶️ [에이전트 챗봇(nano) 연산 시작] 입력 프롬프트: {user_prompt}")

        # 인증된 요청 컨텍스트가 있을 때만 도구(DB 접근)를 활성화한다.
        tools_enabled = member_id is not None and project_id is not None

        system_content = f"You are a helpful AI assistant for the 'Secome' project management tool. Answer in Korean. Please provide the output in {output_format} format."
        if tools_enabled:
            system_content += (
                f"\n\n[요청자 컨텍스트] 현재 요청자의 member_id={member_id}, "
                f"현재 프로젝트 project_id={project_id} 입니다. "
                "프로젝트/문서 관련 도구를 호출할 때는 반드시 이 project_id를 사용하세요. "
                "요청자가 접근 권한이 없는 데이터는 조회할 수 없습니다."
            )
        if context:
            system_content += f"\n\n[백엔드에서 넘겨준 참조 문서(Context)]\n{context}"

        messages = [
            {"role": "system", "content": system_content},
            {"role": "user", "content": user_prompt},
        ]

        async with httpx.AsyncClient(timeout=60.0) as client:
            # 최대 5번의 핑퐁(While loop)으로 도구 호출 제어
            for attempt in range(5):
                payload = {
                    "model": CHAT_MODEL,
                    "messages": messages,
                    "max_tokens": CHAT_MAX_TOKENS,
                    "temperature": CHAT_TEMPERATURE,
                }
                if tools_enabled:
                    payload["tools"] = TOOLS_SCHEMA
                    payload["tool_choice"] = "auto"

                try:
                    response = await client.post(self.chat_url, headers=self.headers, json=payload)
                    response.raise_for_status()
                    result_json = response.json()

                    choices = result_json.get("choices") or []
                    if not choices:
                        raise ValueError("빈 choices 응답")
                    message = choices[0].get("message", {})
                    # LLM의 응답을 그대로 대화 기록에 추가 (tool_calls가 포함되어 있을 수 있음)
                    messages.append(message)
                except Exception:
                    # GMS(외부 LLM) 통신 실패는 서버 오류로 명확히 전달한다. (상세 내용은 로그로만)
                    logger.exception("GMS API 호출 오류")
                    raise HTTPException(status_code=502, detail="AI 응답 생성 중 오류가 발생했습니다.")

                if tools_enabled and message.get("tool_calls"):
                    print(f"🛠️ [도구 호출 감지 - {attempt+1}차] {len(message['tool_calls'])}개의 함수 호출")
                    for tool_call in message["tool_calls"]:
                        func_name = tool_call["function"]["name"]
                        func_result_str = await self._execute_tool(
                            func_name,
                            tool_call["function"]["arguments"],
                            member_id=member_id,
                            project_id=project_id,
                        )
                        # 도구 실행 결과를 LLM에게 반환하는 메시지 추가
                        messages.append({
                            "role": "tool",
                            "tool_call_id": tool_call["id"],
                            "name": func_name,
                            "content": func_result_str
                        })

                    # 결과(tool 역할)를 추가했으므로 루프를 돌아 LLM에게 다시 전송
                    continue

                # tool_calls가 없으면 최종 텍스트 응답임
                final_text = message.get("content", "")
                print("✅ [에이전트 챗봇 연산 완료]\n")
                return {"summary": final_text}

            print("⚠️ [에이전트 강제 종료] 최대 호출 횟수(5회) 초과")
            raise HTTPException(
                status_code=504,
                detail="정보를 검색하는 데 너무 많은 시간이 소요되어 응답을 완료하지 못했습니다.",
            )

    async def _execute_tool(self, func_name: str, raw_arguments: str, member_id: int, project_id: int) -> str:
        """
        LLM이 요청한 도구를 인가 검증과 함께 실행하고, 결과를 문자열로 직렬화해 반환한다.

        - LLM이 지정한 project_id는 신뢰하지 않고, 인증된 세션의 project_id로 강제 치환한다.
        - 요청자(member_id)는 requester_id로 주입되어 각 도구에서 멤버십이 검증된다.
        """
        try:
            func_args = json.loads(raw_arguments)
        except (json.JSONDecodeError, TypeError) as e:
            print(f"   -> [도구 인자 파싱 실패] {func_name}: {e}")
            return f"Error: invalid arguments for {func_name}."

        print(f"   - 실행 도구: {func_name}, 파라미터(원본): {func_args}")

        if func_name not in AVAILABLE_TOOLS:
            print(f"   -> [도구 없음] {func_name}")
            return f"Error: Tool {func_name} not found."

        # LLM이 넘긴 project_id는 무시하고, 인증된 세션의 project_id로 강제 치환한다.
        if "project_id" in func_args:
            func_args["project_id"] = project_id

        func_to_call = AVAILABLE_TOOLS[func_name]
        try:
            func_result = await func_to_call(requester_id=member_id, **func_args)
            # datetime 등을 직렬화하기 위해 default=str 설정
            func_result_str = json.dumps(func_result, default=str, ensure_ascii=False)
            print(f"   -> [도구 실행 성공] 데이터 크기: {len(func_result_str)} bytes")
            return func_result_str
        except AuthorizationError as e:
            # 인가 실패는 LLM에게 명확히 알려 사용자에게 정중히 안내하도록 한다. (내부 상세는 로그로만)
            logger.warning("도구 인가 거부: %s", e)
            print(f"   -> [도구 인가 거부] {func_name}")
            return "Error: 요청자에게 해당 데이터에 대한 접근 권한이 없습니다. 사용자에게 접근 권한이 없다고 안내하세요."
        except TypeError as e:
            # 잘못된 인자 조합(LLM이 잘못된 파라미터를 넘긴 경우)
            print(f"   -> [도구 인자 오류] {func_name}: {e}")
            return f"Error: invalid arguments for {func_name}."
        except Exception as e:
            logger.exception("도구 실행 실패: %s", func_name)
            print(f"   -> [도구 실행 실패] {e}")
            return f"Error executing {func_name}."


ai_service = AIService()
