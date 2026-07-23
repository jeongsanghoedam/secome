import { http, HttpResponse } from 'msw';

export const handlers = [
  // 로그아웃 Mock API
  http.post('/api/auth/logout', () => {
    return new HttpResponse(null, {
      status: 200,
      headers: {
        'Set-Cookie': 'refreshToken=; HttpOnly; Secure; Path=/; Max-Age=0',
      },
    });
  }),
  // 프로젝트 목록 Mock API (빈 배열 반환하여 온보딩 유도)
  http.get('/api/project/me', () => {
    return HttpResponse.json([]);
  }),
  // 프로젝트 생성 Mock API
  http.post('/api/projects', async () => {
    return HttpResponse.json(
      {
        projectId: 1,
        projectName: "Mock Project",
        description: "Mock Description",
        role: "LEADER",
        createdAt: new Date().toISOString(),
      },
      { status: 201 }
    );
  }),
];
