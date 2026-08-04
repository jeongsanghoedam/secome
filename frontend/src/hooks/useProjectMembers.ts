import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export interface ProjectMember {
  memberId: number;
  email: string | null;
  name: string | null;
  profileImageUrl?: string;
  role: string;
  /** 조회 시점의 WS 연결 여부 — 저장된 값이 아니라 스냅샷이다. */
  online: boolean;
}

export const useProjectMembers = (projectId: string | number | undefined) => {
  return useQuery({
    queryKey: ['project', projectId, 'members'],
    queryFn: async () => {
      const data = await api.get<ProjectMember[]>(`/api/projects/${projectId}/members`);
      return Array.isArray(data) ? data : [];
    },
    enabled: !!projectId,
    // online 이 조회 시점 스냅샷이라 주기적으로 다시 본다 (헤더 프레즌스 표시용).
    // 5초 = 접속/이탈이 체감되는 상한. useConnectedMembers 와 같은 주기다.
    refetchInterval: 5_000,
  });
};
