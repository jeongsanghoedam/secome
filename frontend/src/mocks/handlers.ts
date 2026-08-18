import { http, HttpResponse } from 'msw';

import { documentHandlers } from './documentHandlers';
import { graphHandlers } from './graphHandlers';
import { timelineHandlers } from './timelineHandlers';

export const handlers = [
  ...documentHandlers,
  ...graphHandlers,
  ...timelineHandlers,
  // 로그아웃 Mock API
  http.post('/api/auth/logout', () => {
    return new HttpResponse(null, {
      status: 200,
      headers: {
        'Set-Cookie': 'refreshToken=; HttpOnly; Secure; Path=/; Max-Age=0',
      },
    });
  }),
  // 프로젝트 목록 Mock API
  http.get('/api/projects/me', () => {
    return HttpResponse.json([
      { projectId: 1, projectName: '정상회담 MVP', role: 'LEADER' },
      { projectId: 4, projectName: '사이드 프로젝트', role: 'MEMBER' }
    ]);
  }),
  // 프로젝트 상세 정보 Mock API
  http.get('/api/projects/:projectId', ({ params }) => {
    const { projectId } = params;
    if (projectId === '1' || projectId === '4') {
      return HttpResponse.json({
        projectId: Number(projectId),
        projectName: projectId === '1' ? '정상회담 MVP' : '사이드 프로젝트',
        description: 'AI 회의 도구 개발 팀',
        memberCount: 4,
        createdBy: 7,
        createdAt: '2026-07-16T16:32:00+09:00'
      });
    }
    return new HttpResponse(null, { status: 404 });
  }),
  // 프로젝트 생성 Mock API
  http.post('/api/projects', async () => {
    return HttpResponse.json(
      {
        projectId: 1,
        projectName: '목 프로젝트',
        description: '목 설명',
        role: 'LEADER',
        createdAt: new Date().toISOString(),
      },
      { status: 201 }
    );
  }),
  // 프로젝트 수정 Mock API
  http.patch('/api/projects/:projectId', async ({ request, params }) => {
    const { projectId } = params;
    const body = (await request.json()) as { projectName: string; description?: string };
    return HttpResponse.json({
      projectId: Number(projectId),
      projectName: body.projectName,
      description: body.description || '',
      role: 'LEADER',
      createdAt: '2026-07-28T01:00:00Z',
    });
  }),
  // 회의 목록 조회
  http.get('/api/projects/:projectId/meetings', () => {
    return HttpResponse.json([
      {
        id: 1,
        title: '스펙 세션',
        startAt: new Date().toISOString(),
        totalDurationMinutes: 50,
        hostName: '우재현',
        participantsCount: 4,
        topics: ['지난 스프린트 회고', '이번 스프린트 목표'],
      },
    ]);
  }),
  // 회의 생성
  http.post('/api/meetings', async ({ request }) => {
    const body = (await request.json()) as { title: string; startAt: string };
    return HttpResponse.json(
      {
        id: 2,
        projectId: 1,
        title: body.title,
        startAt: body.startAt,
        endAt: new Date(Date.now() + 50 * 60 * 1000).toISOString(),
        host: { memberId: 1 },
        participants: [],
      },
      { status: 201 }
    );
  }),
  // 회의 입장
  http.post('/api/meetings/:meetingId/join', () => {
    return HttpResponse.json({
      meetingId: 1,
      livekitUrl: 'wss://mock.livekit.cloud',
      accessToken: 'mock-livekit-token',
      role: 'HOST',
    });
  }),
  // 프로젝트 멤버 추가
  http.post('/api/projects/:projectId/members', async ({ request, params }) => {
    const { projectId } = params;
    const body = (await request.json()) as { memberIds: number[] };
    return HttpResponse.json(
      body.memberIds.map((memberId) => ({
        projectId: Number(projectId),
        memberId,
        role: 'MEMBER',
        joinedAt: new Date().toISOString(),
      })),
      { status: 201 }
    );
  }),
  // 프로젝트 멤버 조회
  http.get('/api/projects/:projectId/members', () => {
    return HttpResponse.json([
      {
        memberId: 1,
        email: 'user@ssafy.com',
        name: 'secome',
        profileImageUrl: '',
        role: 'LEADER',
      },
      {
        memberId: 2,
        email: 'member@ssafy.com',
        name: 'team_member',
        profileImageUrl: '',
        role: 'MEMBER',
      },
      // 프로필 조회가 비어 있는 멤버 (구글 프로필에 name 없음) — null 안전 처리 회귀 테스트용
      {
        memberId: 3,
        email: null,
        name: null,
        profileImageUrl: '',
        role: 'MEMBER',
      },
    ]);
  }),
  // 이메일로 유저 검색. 실제 백엔드처럼 숫자만으로 된 경로는 아래 memberId 조회로 넘긴다
  http.get('/api/members/:email', ({ request, params }) => {
    const email = decodeURIComponent(String(params.email));
    if (!/\D/.test(email)) return;
    const limit = Number(new URL(request.url).searchParams.get('limit')) || 10;
    const users = [
      { memberId: 1, email: 'user@ssafy.com', name: 'secome', profileImageUrl: '' },
      { memberId: 2, email: 'member@ssafy.com', name: 'team_member', profileImageUrl: '' },
      { memberId: 4, email: 'kim@ssafy.com', name: '김싸피', profileImageUrl: '' },
      { memberId: 5, email: 'lee@naver.com', name: '이코딩', profileImageUrl: '' },
      { memberId: 6, email: 'park@gmail.com', name: '박테스트', profileImageUrl: '' },
    ];
    return HttpResponse.json(
      users.filter((user) => user.email.toLowerCase().includes(email.toLowerCase())).slice(0, limit),
    );
  }),
  // 유저 정보 조회
  http.get('/api/members/:memberId', ({ params }) => {
    const { memberId } = params;
    return HttpResponse.json({
      memberId: Number(memberId),
      email: 'user@ssafy.com',
      name: 'secome',
      profileImageUrl: '',
      createdAt: '2026-07-27T10:33:00Z',
    });
  }),
];
