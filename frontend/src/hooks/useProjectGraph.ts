import { useQuery } from '@tanstack/react-query';

import { type DocumentCategory } from '@/hooks/useDocuments';
import { api } from '@/lib/api';

export type GraphNodeType = 'FOLDER' | 'DOCUMENT' | 'MINUTES';
export type GraphEdgeType = 'HIERARCHY' | 'REFERENCE' | 'MEETING_REF' | 'KEYWORD';

export interface GraphNode {
  /** "타입:원본ID" 형식 — 타입이 달라도 충돌하지 않는다 */
  id: string;
  type: GraphNodeType;
  label: string;
  /** DOCUMENT 에만 있다 */
  category: DocumentCategory | null;
  folderId: string | null;
  /** 클릭 라우팅용 원본 ID — DOCUMENT 는 문서 UUID, MINUTES 는 meetingId */
  refId: string;
  degree: number;
}

export interface GraphLink {
  source: string;
  target: string;
  type: GraphEdgeType;
  weight: number;
}

export interface ProjectGraph {
  nodes: GraphNode[];
  links: GraphLink[];
}

export const GRAPH_QUERY_KEY = (projectId: string | number) => ['project', projectId, 'graph'];

export const useProjectGraph = (projectId: string | undefined) => {
  return useQuery({
    queryKey: GRAPH_QUERY_KEY(projectId ?? ''),
    queryFn: () => api.get<ProjectGraph>(`/api/projects/${projectId}/graph`),
    enabled: !!projectId,
    staleTime: 30_000,
  });
};
