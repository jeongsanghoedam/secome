import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export interface ProjectDetail {
  projectId: number;
  projectName: string;
  description: string;
  memberCount: number;
  createdBy: number;
  createdAt: string;
}

export const useProjectDetail = (projectId: string | number | undefined) => {
  return useQuery({
    queryKey: ['projects', String(projectId)],
    queryFn: async () => {
      return await api.get<ProjectDetail>(`/api/projects/${projectId}`);
    },
    enabled: !!projectId,
  });
};
