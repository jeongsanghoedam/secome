import { useMutation, useQueryClient } from '@tanstack/react-query';

import { api, ApiError } from '@/lib/api';

import { DocumentCategory, TREE_QUERY_KEY } from './useDocuments';

const SETUP_ERROR_MESSAGES: Record<string, string> = {
  PROJECT_007: '프로젝트를 찾을 수 없습니다.',
  DOC_004: '이 프로젝트의 멤버만 이용할 수 있습니다.',
  AI_003: '이 프로젝트의 멤버만 이용할 수 있습니다.',
  PROJECT_001: '리더만 인터뷰 답변을 저장할 수 있습니다.',
  PROJECT_011: '인터뷰 문답이 이미 최대치(30개)에 도달했습니다.',
  COMMON_001: '입력값을 확인해 주세요.',
  COMMON_500: 'AI 서버 호출에 실패했습니다. 잠시 후 다시 시도해 주세요.',
};

export function setupErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code && SETUP_ERROR_MESSAGES[error.code]) {
    return SETUP_ERROR_MESSAGES[error.code];
  }
  return '요청에 실패했습니다. 잠시 후 다시 시도해 주세요.';
}

interface InterviewQuestionRecommendation {
  questions: string[];
  totalCount: number;
  maxCount: number;
}

/** 추가 조사 질문 추천(~2초, 저장 없음). 라운드마다 다시 부른다 — 응답을 캐시하지 않는다. */
export const useInterviewQuestionRecommendations = (projectId: string) =>
  useMutation({
    mutationFn: () =>
      api.post<InterviewQuestionRecommendation>(
        `/api/projects/${projectId}/interview-question-recommendations`,
      ),
  });

export interface InterviewAnswerInput {
  questionText: string;
  /** null = 건너뜀. 빈 문자열도 건너뜀으로 취급해 null 로 보낸다 */
  answerText: string | null;
}

/** 인터뷰 문답 저장(리더 전용, 멱등). 노출된 질문 전부를 건너뜀 포함해 보내야 한다. */
export const useAppendInterviewAnswers = (projectId: string) =>
  useMutation({
    mutationFn: (interviewAnswers: InterviewAnswerInput[]) =>
      api.post<{ totalCount: number }>(`/api/projects/${projectId}/interview-answers`, {
        interviewAnswers,
      }),
  });

export interface TemplateRecommendation {
  title: string;
  description: string;
}

interface TemplateRecommendationsResponse {
  recommendedTemplates: TemplateRecommendation[];
  additionalTemplates: TemplateRecommendation[];
}

/** 문서 템플릿 추천. 실측 36~62초 — 자동 재시도 금지, 사용자 액션으로만 재시도. */
export const useTemplateRecommendations = (projectId: string) =>
  useMutation({
    mutationFn: () =>
      api.post<TemplateRecommendationsResponse>(
        `/api/projects/${projectId}/documents/template-recommendations`,
      ),
  });

interface CreateAiDraftInput {
  title: string;
  description?: string;
  siblingTitles?: string[];
}

interface CreateAiDraftResponse {
  id: string;
  projectId: number;
  category: DocumentCategory;
  title: string;
  createdAt: string;
}

/** 서류 한 건의 AI 초안 생성(수십 초~수 분). 동시 호출 5건 제한은 호출부(위저드)가 지킨다. */
export const useCreateAiDraft = (projectId: string) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: CreateAiDraftInput) =>
      api.post<CreateAiDraftResponse>(`/api/projects/${projectId}/documents/ai-drafts`, input),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
    },
  });
};
