import { NextResponse } from 'next/server';
import type { NextRequest } from 'next/server';

export function middleware(request: NextRequest) {
  // TODO: 실제 백엔드와 연동 시 사용할 쿠키 이름으로 변경 필요
  const token = request.cookies.get('accessToken')?.value;
  const isLoginPage = request.nextUrl.pathname.startsWith('/login');

  // 이미 로그인된 사용자가 /login에 접근하면 대시보드 페이지로 리다이렉트
  if (isLoginPage && token) {
    return NextResponse.redirect(new URL('/dashboard', request.url));
  }

  // TODO: 미인증 사용자가 보호된 페이지에 접근 시 /login으로 리다이렉트하는 로직 추가 필요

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
