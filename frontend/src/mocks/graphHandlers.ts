import { http, HttpResponse } from 'msw';

/**
 * 지식 그래프 Mock API. 백엔드가 계산해서 주는 형태(nodes/links)를 그대로 흉내낸다 —
 * 네 가지 엣지 타입과 폴더 뭉침이 한 화면에 다 보이도록 짠 표본이다.
 */
const FOLDERS = [
  { id: 'f1', name: '기획', parentId: null },
  { id: 'f2', name: '설계', parentId: null },
  { id: 'f3', name: 'API', parentId: 'f2' },
];

const DOCUMENTS = [
  { id: 'd1', title: '서비스 기획서', folderId: 'f1', category: 'PLANNING' },
  { id: 'd2', title: '요구사항 정의', folderId: 'f1', category: 'PLANNING' },
  { id: 'd3', title: '시스템 아키텍처', folderId: 'f2', category: 'SPECIFICATION' },
  { id: 'd4', title: 'DB 설계', folderId: 'f2', category: 'SPECIFICATION' },
  { id: 'd5', title: '인증 API 명세', folderId: 'f3', category: 'SPECIFICATION' },
  { id: 'd6', title: '문서 API 명세', folderId: 'f3', category: 'SPECIFICATION' },
  { id: 'd7', title: '7월 회고', folderId: null, category: 'RETROSPECTIVE' },
];

const MINUTES = [
  { id: 'm1', title: '주간 회의록 1주차', meetingId: '1' },
  { id: 'm2', title: '주간 회의록 2주차', meetingId: '2' },
];

const LINKS = [
  // 폴더 계층 + 문서 소속 — 같은 폴더 문서를 폴더 노드 주위로 뭉치게 하는 축
  { source: 'folder:f3', target: 'folder:f2', type: 'HIERARCHY', weight: 3.0 },
  { source: 'doc:d1', target: 'folder:f1', type: 'HIERARCHY', weight: 3.0 },
  { source: 'doc:d2', target: 'folder:f1', type: 'HIERARCHY', weight: 3.0 },
  { source: 'doc:d3', target: 'folder:f2', type: 'HIERARCHY', weight: 3.0 },
  { source: 'doc:d4', target: 'folder:f2', type: 'HIERARCHY', weight: 3.0 },
  { source: 'doc:d5', target: 'folder:f3', type: 'HIERARCHY', weight: 3.0 },
  { source: 'doc:d6', target: 'folder:f3', type: 'HIERARCHY', weight: 3.0 },
  // 본문 [[제목]] 참조 — 파티클이 흐르는 선
  { source: 'doc:d3', target: 'doc:d4', type: 'REFERENCE', weight: 2.0 },
  { source: 'doc:d5', target: 'doc:d3', type: 'REFERENCE', weight: 2.0 },
  // 회의 참고 문서
  { source: 'minutes:m1', target: 'doc:d1', type: 'MEETING_REF', weight: 2.0 },
  { source: 'minutes:m2', target: 'doc:d5', type: 'MEETING_REF', weight: 2.0 },
  // 공통 키워드
  { source: 'doc:d5', target: 'doc:d6', type: 'KEYWORD', weight: 1.5 },
  { source: 'doc:d2', target: 'doc:d7', type: 'KEYWORD', weight: 1.0 },
  { source: 'minutes:m1', target: 'minutes:m2', type: 'KEYWORD', weight: 1.0 },
];

/** 백엔드처럼 엣지를 다 만든 뒤에 degree 를 센다 */
function degreeOf(nodeId: string) {
  return LINKS.filter((link) => link.source === nodeId || link.target === nodeId).length;
}

const NODES = [
  ...FOLDERS.map((folder) => ({
    id: `folder:${folder.id}`,
    type: 'FOLDER' as const,
    label: folder.name,
    category: null,
    folderId: null,
    refId: folder.id,
    degree: degreeOf(`folder:${folder.id}`),
  })),
  ...DOCUMENTS.map((document) => ({
    id: `doc:${document.id}`,
    type: 'DOCUMENT' as const,
    label: document.title,
    category: document.category,
    folderId: document.folderId,
    refId: document.id,
    degree: degreeOf(`doc:${document.id}`),
  })),
  ...MINUTES.map((minutes) => ({
    id: `minutes:${minutes.id}`,
    type: 'MINUTES' as const,
    label: minutes.title,
    category: null,
    folderId: null,
    refId: minutes.meetingId,
    degree: degreeOf(`minutes:${minutes.id}`),
  })),
];

export const graphHandlers = [
  http.get('/api/projects/:projectId/graph', () => {
    return HttpResponse.json({ nodes: NODES, links: LINKS });
  }),
];
