"""
최종 회의록 프롬프트.

사용처 : POST /ai/meetings/final-summary  →  meetings/service.py 의 generate_final_meeting_summary()
모델   : gpt-5 (llm/client.py 의 call_summary_model)
입력   : FinalMeetingSummaryRequest (회의 정보 + 전체 대화 로그) + 프로젝트 문서 전체(DB 조회)
출력   : 마크다운 최종 회의록

주의
  - **세션 요약을 입력으로 받지 않는다.** 전체 대화 로그를 직접 읽고 쓴다.
    (session-summary 엔드포인트 자체는 남아 있지만 이 경로와 연결되지 않는다)
  - **참고 문서를 요청으로 받지 않는다.** 프로젝트의 모든 문서를 AI 서버가 DB 에서 직접 읽는다.
    RAG(유사도 상위 N건)가 아니라 전량이다 — 상위 5건으로 좁히면 '모든 서류를 참고한다'는
    목적에 어긋나고, 회의 결정이 어느 문서와 부딪히는지 놓친다.
  - 회의록(MEETING_NOTE) 문서도 함께 들어온다. 지난 회의의 기록이므로 이번 회의의 결정으로
    착각하지 않도록 프롬프트에서 분류를 밝히고 명시적으로 경고한다.
"""
from meetings.prompts.base import MARKDOWN_DEVELOPER_PROMPT
from meetings.schemas import FinalMeetingSummaryRequest

DEVELOPER_PROMPT = MARKDOWN_DEVELOPER_PROMPT

# 프롬프트에 실을 최대 길이.
MAX_TRANSCRIPT_CHARS = 30000
# 문서 1건당, 그리고 문서 전체 합계 상한. 문서가 많은 프로젝트에서 프롬프트가
# 무한정 커지는 것을 막는다. 잘린 문서는 (이하 생략) 으로 표시한다.
MAX_DOC_CHARS = 6000
MAX_DOCS_TOTAL_CHARS = 60000


def build_documents_block(documents: list[dict]) -> str:
    """프로젝트 문서 목록을 프롬프트에 실을 문자열로 만든다. 예산을 넘으면 자른다."""
    if not documents:
        return "(이 프로젝트에는 등록된 문서가 없습니다.)"

    parts = []
    used = 0
    for doc in documents:
        body = (doc.get("content") or "").strip()
        if not body:
            continue

        remaining = MAX_DOCS_TOTAL_CHARS - used
        if remaining <= 0:
            parts.append("(문서가 많아 이후 문서는 생략되었습니다.)")
            break

        limit = min(MAX_DOC_CHARS, remaining)
        clipped = body[:limit]
        if len(body) > limit:
            clipped += "\n(이하 생략)"

        parts.append(f"### [{doc.get('category')}] {doc.get('title')}\n{clipped}")
        used += len(clipped)

    if not parts:
        return "(이 프로젝트에는 본문이 있는 문서가 없습니다.)"
    return "\n\n".join(parts)


def build(data: FinalMeetingSummaryRequest, documents_block: str) -> str:
    prompt = (
        f"다음은 방금 종료된 '{data.meetingTitle}' 회의의 전체 대화 기록과, "
        "이 프로젝트에 등록된 문서 전체다. 둘을 종합해 완성된 '최종 회의록'을 "
        "마크다운으로 작성해 줘.\n\n"
    )

    if data.purpose:
        prompt += f"- 회의 목적: {data.purpose}\n"
    if data.decisionGoal:
        prompt += f"- 의결 목표: {data.decisionGoal}\n"

    prompt += "\n## 전체 대화 기록(STT)\n"
    if data.transcripts:
        lines = []
        used = 0
        for t in data.transcripts:
            line = f"[{t.spokenAt}] {t.speaker}: {t.content}"
            if used + len(line) > MAX_TRANSCRIPT_CHARS:
                lines.append("(대화가 길어 이후 발화는 생략되었습니다.)")
                break
            lines.append(line)
            used += len(line)
        prompt += "\n".join(lines) + "\n"
    else:
        prompt += "(대화 기록이 제공되지 않았습니다.)\n"

    prompt += f"\n## 프로젝트 문서 전체\n{documents_block}\n"

    prompt += (
        "\n작성 규칙:\n"
        "- 회의록의 근거는 **대화 기록**이다. 프로젝트 문서는 용어와 기존 결정을 맞추고, "
        "이번 결정이 기존 문서와 어긋나는 지점을 짚는 데만 쓸 것.\n"
        "- **문서에 적힌 내용을 이번 회의의 결정으로 옮겨 적지 말 것.** 특히 분류가 "
        "MEETING_NOTE 인 문서는 **지난 회의의 기록**이다. 그 결정을 이번 회의 결정으로 "
        "착각하지 말 것.\n"
        "- 대화에서 확정되지 않은 것을 결정 사항으로 쓰지 말 것. 논의만 있었다면 "
        "'논의'로 남기고, 미결이면 미결로 적을 것.\n"
        "- 이번 결정으로 기존 문서를 고쳐야 한다면 어떤 문서의 무엇인지 함께 적을 것.\n"
        "- 담당자와 기한이 대화에 나왔다면 후속 작업에 빠뜨리지 말 것.\n"
        "- 대화 기록이 비어 있으면 내용을 지어내지 말고, 자료가 없다는 점을 밝힌 뒤 "
        "빈 양식만 제시할 것.\n"
    )
    return prompt
