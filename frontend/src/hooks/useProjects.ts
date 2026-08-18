import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

/** 백엔드 project/domain/ProjectRole.java 와 1:1 대응 */
export type ProjectRole = 'LEADER' | 'MEMBER';

/** GET /api/projects/me 의 한 항목 — 내가 속한 프로젝트와 그 안에서의 내 역할 */
export interface MyProject {
  projectId: number;
  projectName: string;
  role: ProjectRole;
  imageUrl: string | null;
}

export const PROJECTS_QUERY_KEY = ['projects'];

export const useProjects = () => {
  return useQuery({
    queryKey: PROJECTS_QUERY_KEY,
    queryFn: () => api.get<MyProject[]>('/api/projects/me'),
  });
};

/**
 * 이 프로젝트에서의 내 역할. 리더 전용 기능(멤버 초대·초대 코드 발급)을 노출할지 정할 때 쓴다.
 * 목록 조회는 사이드바가 이미 캐시하고 있어 추가 요청이 나가지 않는다.
 * 아직 모르면(로딩·실패) undefined — 그때는 리더 전용 UI 를 숨긴다.
 */
export const useMyProjectRole = (projectId: string | number | undefined) => {
  const { data: projects } = useProjects();
  if (!projectId) return undefined;
  return projects?.find((project) => project.projectId === Number(projectId))?.role;
};
