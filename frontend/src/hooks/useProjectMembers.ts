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

/**
 * 프로젝트 멤버 목록.
 *
 * `live` 는 **프레즌스(online 점)를 실시간으로 보여주는 화면만** 켠다. 이 응답은 이름·프로필
 * 조회용으로도 널리 쓰이는데(useMemberNames 등) 이름은 5초마다 바뀌지 않는다 — 예전엔 옵션이
 * 없어서 회의방처럼 프레즌스를 안 쓰는 화면에서도 5초 폴링이 회의 내내 돌았다.
 *
 * 같은 쿼리 키를 여러 곳이 보므로, 한 곳이라도 live 면 그동안은 폴링이 돈다(의도된 동작).
 */
export const useProjectMembers = (
  projectId: string | number | undefined,
  { live = false }: { live?: boolean } = {},
) => {
  return useQuery({
    queryKey: ['project', projectId, 'members'],
    queryFn: async () => {
      const data = await api.get<ProjectMember[]>(`/api/projects/${projectId}/members`);
      return Array.isArray(data) ? data : [];
    },
    enabled: !!projectId,
    // online 은 조회 시점 스냅샷이다 — 5초 = 접속/이탈이 체감되는 상한
    refetchInterval: live ? 5_000 : false,
  });
};
