from typing import Any, Dict, List, Literal, Optional

from pydantic import BaseModel, Field


# ---------------------------------------------------------
# 프로젝트 연혁 항목 생성
#   한 구간(1주)의 회의록·문서 변화와 직전 구간 항목을 받아 연혁 항목 하나를 만든다.
#   무엇이 한 구간인지는 백엔드가 정한다 — 여기서는 받은 재료만 읽고 DB 를 보지 않는다.
#   규칙은 backend/docs/spec/project-timeline.md 를 따른다.
# ---------------------------------------------------------

class MeetingNote(BaseModel):
    title: str = Field(min_length=1)
    content: str = Field(min_length=1)


class TimelineEntryRequest(BaseModel):
    # 사람이 읽는 구간 표기. 파싱하지 않고 프롬프트에 그대로 넣는다.
    periodLabel: str = Field(min_length=1)
    # 그 구간의 회의록. 회의록이 없는 구간은 항목을 만들지 않으므로 빈 배열은 422 다.
    meetingNotes: List[MeetingNote] = Field(min_length=1)
    # 그 구간에 실제로 문서에 반영된 갱신의 문서 제목. 없으면 빈 배열.
    appliedDocuments: List[str] = []
    # 그 구간에 새로 만들어진 문서 제목. 없으면 빈 배열.
    createdDocuments: List[str] = []
    # 직전 구간 응답 그대로. 미결 전환(resolved)과 제안 채점(forecastReview)이 전부 여기서 나온다.
    #
    # 형태를 고정하지 않고 dict 로 받는 이유: 백엔드는 이 응답을 JSON 원본으로 저장했다가
    # 그대로 되돌려 보낸다(ADR 0020). 응답 스키마를 나중에 넓히면 저장된 옛 항목이 새 스키마를
    # 만족하지 못하는데, 여기서 엄격히 검증하면 그 구간 생성이 통째로 422 로 죽는다.
    previousEntry: Optional[Dict[str, Any]] = None


class Decision(BaseModel):
    statement: str
    rationale: str = ""


class ChangedDocument(BaseModel):
    title: str
    summary: str = ""


class OpenIssue(BaseModel):
    statement: str
    reason: str = ""


class ResolvedIssue(BaseModel):
    statement: str
    evidence: str = ""


class Forecast(BaseModel):
    # NEXT = 다음 구간, AFTER_NEXT = 그다음 구간
    horizon: Literal["NEXT", "AFTER_NEXT"]
    statement: str
    # 이 제안의 근거. **빈 값이 올라오지 않는다** — 근거를 못 대는 제안은 서버가 걸러낸다.
    reason: str
    confidence: Literal["HIGH", "LOW"]


class ForecastVerdict(BaseModel):
    statement: str
    # NOT_MENTIONED 는 "안 했다" 가 아니라 "회의록·문서 변경만으로는 알 수 없다" 는 뜻이다.
    # NOT_DONE 과 합쳐 세면 채점이 팀을 실제보다 나쁘게 평가한다.
    verdict: Literal["DONE", "NOT_DONE", "NOT_MENTIONED"]
    evidence: str = ""


class TimelineEntryResponse(BaseModel):
    # 그 구간을 대표하는 한 줄. 회의 제목이 아니라 결과를 쓴다.
    headline: str
    # 아래 목록에는 개수 상한이 없다. 대신 중요한 순서로 정렬돼 온다 — 화면이 앞에서 잘라 접는다.
    decisions: List[Decision] = []
    changedDocs: List[ChangedDocument] = []
    openIssues: List[OpenIssue] = []
    resolved: List[ResolvedIssue] = []
    forecasts: List[Forecast] = []
    forecastReview: List[ForecastVerdict] = []
