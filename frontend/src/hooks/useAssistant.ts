import { useMutation } from '@tanstack/react-query';

import { api, ApiError } from '@/lib/api';

/** 백엔드 AssistantQuestion.MAX_QUESTION_LENGTH 와 같은 값. 넘기면 400 COMMON_001. */
export const MAX_QUESTION_LENGTH = 1000;

interface AssistantAnswer {
  /** 마크다운. 출처는 본문 안에 `[제목](projects/{pid}/documents/{id})` 링크로 들어 있다. */
  answer: string;
}

const ASSISTANT_ERROR_MESSAGES: Record<string, string> = {
  AI_001: '답변 생성에 실패했습니다. 잠시 후 다시 시도해 주세요.',
  AI_002: '검색이 길어져 중단됐어요. 질문을 더 구체적으로 좁혀 주세요.',
  AI_003: '이 프로젝트의 멤버만 어시스턴트를 이용할 수 있습니다.',
  COMMON_001: `질문이 비었거나 ${MAX_QUESTION_LENGTH}자를 넘습니다.`,
};

export function assistantErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code && ASSISTANT_ERROR_MESSAGES[error.code]) {
    return ASSISTANT_ERROR_MESSAGES[error.code];
  }
  return '답변을 받지 못했습니다. 잠시 후 다시 시도해 주세요.';
}

/**
 * 프로젝트 어시스턴트에게 단발 질문. 대화 맥락을 기억하지 않는다(백엔드 계약) —
 * 후속 질문("아까 그거")은 동작하지 않고, 저장도 하지 않는다.
 * 답까지 최대 30초 걸릴 수 있는 느린 뮤테이션이다.
 */
export const useAskAssistant = (projectId: string | undefined) =>
  useMutation({
    mutationFn: async (question: string) => {
      const { answer } = await api.post<AssistantAnswer>(
        `/api/projects/${projectId}/assistant/questions`,
        { question },
      );
      return answer;
    },
  });
