from typing import List, Optional

from pydantic import BaseModel


class TranscriptInput(BaseModel):
    """STT 발화 1건. spokenAt 은 서버가 파싱하지 않고 프롬프트에 그대로 넣는다."""
    speaker: str
    content: str
    spokenAt: str


# ---------------------------------------------------------
# 세션 녹음 STT 변환
#   whisper-1 은 화자 분리를 하지 않는다. 아래 utterances 는 "누가 말했나" 가 아니라
#   시간으로 잘린 구간이다. 화자를 붙이는 건 백엔드 몫이다.
# ---------------------------------------------------------

class SessionTranscribeRequest(BaseModel):
    # 스토리지의 서명된(pre-signed) 오디오 URL. AI 서버가 직접 내려받는다.
    audioUrl: str
    # ISO-639-1. 비우면 whisper 가 언어를 자동 판별한다.
    language: Optional[str] = "ko"


class Utterance(BaseModel):
    """녹음 구간 1건."""
    # 녹음 시작 기준 초. 소수 2자리로 반올림해서 준다.
    startSeconds: float
    endSeconds: float
    text: str


class SessionTranscribeResponse(BaseModel):
    # 음성이 없거나 전부 공백이면 빈 배열.
    utterances: List[Utterance] = []


class SessionSummaryRequest(BaseModel):
    # memberId, projectId 는 RAG 문서 조회 인가에 필수
    memberId: int
    projectId: int
    meetingTitle: str
    sessionTitle: str
    transcripts: List[TranscriptInput] = []
    preMeetingMinutes: Optional[str] = ""


class FinalMeetingSummaryRequest(BaseModel):
    # memberId, projectId 는 프로젝트 문서 열람 인가에 필수
    memberId: int
    projectId: int
    meetingTitle: str
    purpose: Optional[str] = ""
    decisionGoal: Optional[str] = ""
    # 회의 전체 대화 로그(STT). 최종 회의록의 주된 재료다.
    transcripts: List[TranscriptInput] = []
    # 참고 자료로 쓸 프로젝트 문서는 요청으로 받지 않는다. AI 서버가 DB 에서 직접 읽는다.
    # 세션 요약(session-summary 결과)도 더는 입력으로 받지 않는다.
