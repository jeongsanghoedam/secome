import { useMutation, useQueryClient } from '@tanstack/react-query';

import { toast } from '@/components/common';
import { PROJECTS_QUERY_KEY } from '@/hooks/useProjects';
import { api } from '@/lib/api';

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
