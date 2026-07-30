"""
실시간 챗봇 시스템 프롬프트.

사용처 : POST /ai/chat/completions  →  chat/service.py 의 run_agentic_chat()
         (meetings/service.py 의 식순 즉시 요약도 이 경로를 재사용한다)
모델   : gpt-4.1-nano — 'system' 역할을 쓴다. (gpt-5 계열의 'developer' 와 다름)
출력   : output_format 인자에 따라 평문/마크다운

주의
  - **요청자 컨텍스트 블록이 보안의 핵심이다.** 도구가 활성일 때만 붙이고,
    LLM 이 넘긴 project_id 는 신뢰하지 않는다. 실제 치환은 chat/tools.py 의
    execute_tool() 이 강제한다. (프롬프트만으로 인가를 지키지 않는다)
  - context 는 백엔드가 넘긴 참조 텍스트가 그대로 들어간다. 식순 즉시 요약은
    STT 발화 기록 전체를 여기에 싣는다.
"""


def build(
    output_format: str,
    context: str = "",
    member_id: int = None,
    project_id: int = None,
    tools_enabled: bool = False,
) -> str:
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
    return system_content
