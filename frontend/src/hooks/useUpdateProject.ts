import { useMutation, useQueryClient } from '@tanstack/react-query';

import { toast } from '@/components/common';
import { PROJECTS_QUERY_KEY } from '@/hooks/useProjects';
import { api, ApiError } from '@/lib/api';

export interface UpdateProjectParams {
  projectId: number;
  projectName: string;
  description?: string;
}

export const useUpdateProject = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ projectId, projectName, description }: UpdateProjectParams) => {
      const data = await api.patch(`/api/projects/${projectId}`, {
        projectName,
        description,
      });
      return data;
    },
    onSuccess: () => {
      // ['projects'] 는 ['projects', id](상세)의 접두사라 한 번으로 목록·상세가 함께 무효화된다
      queryClient.invalidateQueries({ queryKey: PROJECTS_QUERY_KEY });
    },
    // 성공 문구는 호출부가 정한다(다이얼로그 닫기와 함께). 실패는 여기서 알려
    // 두 번째 호출부가 조용히 넘어가지 않게 한다.
    onError: () => toast.error('프로젝트 정보를 수정하지 못했습니다.'),
  });
};

/** 서버(ProjectImage)와 같은 상한·형식. 넘겨 보내면 413/400 을 맞으니 미리 막는다. */
export const PROJECT_IMAGE_MAX_BYTES = 5 * 1024 * 1024;
export const PROJECT_IMAGE_ACCEPT = 'image/png,image/jpeg,image/webp';

const IMAGE_ERROR_MESSAGES: Record<string, string> = {
  COMMON_001: '이미지 파일을 선택해 주세요.',
  PROJECT_009: 'png · jpeg · webp 형식의 이미지만 올릴 수 있습니다.',
  PROJECT_006: '이 프로젝트의 멤버만 이미지를 변경할 수 있습니다.',
  PROJECT_007: '프로젝트를 찾을 수 없습니다.',
  PROJECT_010: '이미지가 5MB 를 넘습니다.',
  COMMON_006: '파일이 너무 큽니다. 5MB 이하로 올려 주세요.',
};

export function projectImageErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.code && IMAGE_ERROR_MESSAGES[error.code]) return IMAGE_ERROR_MESSAGES[error.code];
    // 요청 자체가 상한을 넘으면 서버가 JSON 본문 없이 413 만 줄 수 있다 — 코드가 비어도 안내한다
    if (error.status === 413) return IMAGE_ERROR_MESSAGES.COMMON_006;
  }
  return '이미지 업로드에 실패했습니다.';
}

/**
 * 프로젝트 대표 이미지 등록·교체. 5MB 이하 png·jpeg·webp, **멤버 누구나** 가능하다 —
 * 이름·설명 수정(리더 전용)과 권한 기준이 다르다.
 *
 * <p>교체하면 URL 이 바뀌고 옛 URL 은 무효가 되므로, 응답의 imageUrl 로 갱신해야 한다.
 */
export const useChangeProjectImage = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: ({ projectId, image }: { projectId: number; image: File }) => {
      // multipart — 파트 이름은 서버의 @RequestPart("image") 와 같아야 한다
      const form = new FormData();
      form.append('image', image);
      return api.patch<{ imageUrl: string }>(`/api/projects/${projectId}/image`, form);
    },
    onSuccess: () => {
      // 사이드바 헤더·프로젝트 셀렉터가 쓰는 목록(imageUrl 포함)을 다시 받는다
      queryClient.invalidateQueries({ queryKey: ['projects'] });
    },
  });
};
