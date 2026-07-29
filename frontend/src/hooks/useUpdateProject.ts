import { useMutation, useQueryClient } from '@tanstack/react-query';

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
    onSuccess: (_, variables) => {
      // 프로젝트 목록 무효화
      queryClient.invalidateQueries({ queryKey: ['projects'] });
      // 프로젝트 상세 조회 무효화
      queryClient.invalidateQueries({ queryKey: ['projects', String(variables.projectId)] });
    },
  });
};
