from typing import List, Optional

from pydantic import BaseModel, Field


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
    """
    최종 회의록 요청. **필드가 transcripts 하나뿐이다.**

    빠진 것과 그 이유:
      - memberId / projectId : DB 를 아예 보지 않게 되어 쓸 데가 없다. 멤버십 검증도 없다.
      - meetingTitle / purpose / decisionGoal : 모델이 대화 내용에서 추론한다.
      - 프로젝트 문서 : 참조하지 않는다(예전의 DB 전량 조회는 제거됨).
      - 세션 요약(session-summary 결과) : 입력으로 받지 않는다.
    """
    # 회의 전체 STT. 백엔드가 저장해 둔 발화 전체를 회의가 끝난 뒤 한 번에 담아 보낸다.
    #
    # 타입이 TranscriptInput 이 아니라 Utterance 다 — session-transcribe 응답을 그대로
    # 저장해 두었다가 그대로 되돌려 보내는 형태이기 때문이다. 즉 **화자 정보가 없다.**
    # 회의록에 "누가 말했는지" 를 담을 수 없고, 담당자는 발화 내용에서만 추론된다.
    # (session-summary / revision-suggest 는 여전히 화자가 있는 TranscriptInput 을 받는다)
    #
    # 기본값이 없고 min_length=1 이다 — 유일한 입력이라 빠진 요청도 빈 배열도 실수다.
    # 둘 다 422 로 먼저 막는다. 통과시키면 자료 없이 gpt-5 호출이 나가고, 빈 양식만 담긴
    # 회의록이 정상 응답(200)으로 저장돼 버린다.
    transcripts: List[Utterance] = Field(min_length=1)
