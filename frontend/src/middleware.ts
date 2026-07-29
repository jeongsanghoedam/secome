import { NextResponse } from 'next/server';
import type { NextRequest } from 'next/server';

export async function middleware(request: NextRequest) {
  // TODO: 실제 백엔드와 연동 시 사용할 쿠키 이름으로 변경 필요
  const token = request.cookies.get('accessToken')?.value;
  const isLoginPage = request.nextUrl.pathname.startsWith('/login');

  // 이미 로그인된 사용자가 /login에 접근하면 프로젝트 목록을 확인하여 리다이렉트
  if (isLoginPage && token) {
    try {
      // 서버사이드(Edge)에서 직접 API를 호출
      const backendUrl = process.env.BACKEND_URL || 'http://localhost:3000';
      const res = await fetch(`${backendUrl}/api/projects/me`, {
        headers: {
          Authorization: `Bearer ${token}`
        }
      });
      
      if (res.ok) {
        const projects = await res.json();
        if (Array.isArray(projects) && projects.length === 0) {
          return NextResponse.redirect(new URL('/onboarding', request.url));
        } else if (Array.isArray(projects) && projects.length > 0) {
          return NextResponse.redirect(new URL(`/projects/${projects[0].projectId}/dashboard`, request.url));
        }
      }
    } catch (error) {
      console.error('Failed to fetch projects in middleware:', error);
    }
    
    // 만약 API 호출에 실패하거나 응답이 이상하다면 일단 /onboarding으로 보냅니다
    return NextResponse.redirect(new URL('/onboarding', request.url));
  }

  return NextResponse.next();
}

export const config = {
  // 미들웨어가 실행될 경로 설정
  matcher: [
    /*
     * Match all request paths except for the ones starting with:
     * - api (API routes)
     * - _next/static (static files)
     * - _next/image (image optimization files)
     * - favicon.ico (favicon file)
     */
    '/((?!api|_next/static|_next/image|favicon.ico).*)',
  ],
};
