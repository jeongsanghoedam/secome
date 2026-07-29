import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export interface ProjectMember {
  memberId: number;
  email: string;
  name: string;
  nickname?: string;
  profileImageUrl?: string;
  role: string;
}

export const useProjectMembers = (projectId: string | number | undefined) => {
  return useQuery({
    queryKey: ['project', projectId, 'members'],
    queryFn: async () => {
      const data = await api.get<ProjectMember[]>(`/api/projects/${projectId}/members`);
      return Array.isArray(data) ? data : [];
    },
    enabled: !!projectId,
  });
};
