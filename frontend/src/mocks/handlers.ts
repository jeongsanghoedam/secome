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
];
