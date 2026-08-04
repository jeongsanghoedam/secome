import { NextResponse } from 'next/server';
import type { NextRequest } from 'next/server';

import {
  ACCESS_TOKEN_COOKIE,
  REFRESH_TOKEN_COOKIE,
  REISSUE_PATH,
  isAccessTokenExpiring,
  resolveBackendUrl,
  type TokenReissueResponse,
} from '@/lib/auth';

/**
 * 리이슈 결과.
 * `retriable` 은 "RT 가 죽었는지"와 "백엔드에 못 닿았는지"를 구분한다.
 * 이 구분이 없으면 백엔드가 잠깐 흔들릴 때 전체 사용자를 로그아웃시킨다.
 */
type ReissueOutcome =
  | { ok: true; accessToken: string; expiresIn: number; setCookies: string[] }
  | { ok: false; retriable: boolean };

/** RT 로 AT 를 재발급한다. rewrites 를 타지 않도록 백엔드를 직접 부른다(자기 요청 방지). */
async function reissueTokens(refreshToken: string): Promise<ReissueOutcome> {
  let response: Response;
  try {
    response = await fetch(`${resolveBackendUrl()}${REISSUE_PATH}`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        // RT 은 HttpOnly 라 미들웨어가 손으로 실어 준다.
        Cookie: `${REFRESH_TOKEN_COOKIE}=${refreshToken}`,
      },
      cache: 'no-store',
    });
  } catch (error) {
    // 네트워크 실패 — RT 가 무효라는 근거가 아니다. 쿠키를 지우지 않는다.
    console.error('[middleware] 리이슈 요청 실패:', error);
    return { ok: false, retriable: true };
  }

  // 401 만 "RT 폐기" 신호다 (AUTH_002/003/004). 5xx 는 서버 문제라 로그아웃 사유가 아니다.
  if (response.status === 401) {
    return { ok: false, retriable: false };
  }
  if (!response.ok) {
    return { ok: false, retriable: true };
  }

  const body = (await response.json().catch(() => null)) as TokenReissueResponse | null;
  if (!body?.accessToken) {
    return { ok: false, retriable: true };
  }

  return {
    ok: true,
    accessToken: body.accessToken,
    expiresIn: body.expiresIn,
    // 회전된 RT. Secure·SameSite 를 백엔드가 프로파일별로 정하므로 그대로 흘려보낸다.
    setCookies: response.headers.getSetCookie(),
  };
}

/**
 * 두 쿠키를 모두 raw `set-cookie` 헤더로 붙인다.
 *
 * `NextResponse.cookies.set()` 을 섞어 쓰면 기존 set-cookie 헤더를 재직렬화하면서
 * 먼저 append 해 둔 회전 RT 를 조용히 흘려버린다(검증에서 헤더가 1개만 남았다).
 * 회전 RT 를 잃으면 브라우저는 낡은 RT 를 계속 들고 있고, 서버는 이미 회전했으므로
 * 다음 리이슈가 401 → 사용자가 로그아웃된다. 그래서 여기서는 cookies API 를 쓰지 않는다.
 */
function applyReissuedCookies(
  response: NextResponse,
  reissued: Extract<ReissueOutcome, { ok: true }>,
): NextResponse {
  // HttpOnly 를 붙이지 않는다 — api.ts·useMember.ts 가 document.cookie 로 읽는다.
  response.headers.append(
    'set-cookie',
    `${ACCESS_TOKEN_COOKIE}=${reissued.accessToken}; Path=/; Max-Age=${reissued.expiresIn}; SameSite=Lax`,
  );
  // 회전된 RT. Secure·SameSite·Max-Age 는 백엔드가 프로파일별로 정한 값을 그대로 쓴다.
  for (const cookie of reissued.setCookies) {
    response.headers.append('set-cookie', cookie);
  }
  return response;
}

/**
 * basePath 를 보존하는 리다이렉트.
 * `new URL(path, request.url)` 은 dev 배포의 basePath(/dev)를 지워버려
 * main 서버로 튕긴다 — 반드시 nextUrl.clone() 을 쓴다.
 */
function redirectTo(request: NextRequest, pathname: string): NextResponse {
  const url = request.nextUrl.clone();
  url.pathname = pathname;
  url.search = '';
  return NextResponse.redirect(url);
}

function clearAuthCookies(response: NextResponse): NextResponse {
  response.cookies.set({ name: ACCESS_TOKEN_COOKIE, value: '', path: '/', maxAge: 0 });
  response.cookies.set({ name: REFRESH_TOKEN_COOKIE, value: '', path: '/', maxAge: 0 });
  return response;
}

/** 로그인된 사용자가 /login 에 오면 첫 프로젝트(없으면 온보딩)로 보낸다. */
async function redirectAwayFromLogin(
  request: NextRequest,
  accessToken: string,
): Promise<NextResponse> {
  try {
    const res = await fetch(`${resolveBackendUrl()}/api/projects/me`, {
      headers: { Authorization: `Bearer ${accessToken}` },
      cache: 'no-store',
    });

    if (res.ok) {
      const projects = await res.json();
      if (Array.isArray(projects) && projects.length > 0) {
        return redirectTo(request, `/projects/${projects[0].projectId}/dashboard`);
      }
    }
  } catch (error) {
    console.error('[middleware] 프로젝트 조회 실패:', error);
  }

  // 조회에 실패했거나 프로젝트가 없으면 온보딩으로 보낸다.
  return redirectTo(request, '/onboarding');
}

export async function middleware(request: NextRequest) {
  const isLoginPage = request.nextUrl.pathname.startsWith('/login');
  const refreshToken = request.cookies.get(REFRESH_TOKEN_COOKIE)?.value;

  let accessToken = request.cookies.get(ACCESS_TOKEN_COOKIE)?.value;
  let reissued: Extract<ReissueOutcome, { ok: true }> | null = null;

  // AT 쿠키의 Max-Age 는 AT 수명과 같아서, 만료되면 쿠키째 사라진다.
  // 즉 "AT 없음"의 대부분은 로그아웃이 아니라 만료다 — RT 가 있으면 갱신을 먼저 시도한다.
  const needsReissue = !!refreshToken && (!accessToken || isAccessTokenExpiring(accessToken));

  if (needsReissue) {
    const outcome = await reissueTokens(refreshToken);

    if (outcome.ok) {
      reissued = outcome;
      accessToken = outcome.accessToken;
      // 같은 요청의 서버 컴포넌트((auth)/layout.tsx 등)가 새 AT 를 보게 한다.
      // 응답 쿠키만 세팅하면 이번 렌더는 여전히 토큰 없음으로 판단해 /login 으로 튄다.
      request.cookies.set(ACCESS_TOKEN_COOKIE, outcome.accessToken);
    } else if (!outcome.retriable) {
      // RT 가 만료·위조·불일치 — 재로그인 외에 방법이 없다.
      return clearAuthCookies(
        isLoginPage ? NextResponse.next() : redirectTo(request, '/login'),
      );
    }
    // retriable 이면 쿠키를 보존한 채 통과시킨다. 클라이언트의 401 재시도가 다시 붙는다.
  }

  if (isLoginPage && accessToken) {
    const response = await redirectAwayFromLogin(request, accessToken);
    return reissued ? applyReissuedCookies(response, reissued) : response;
  }

  // 보호 경로의 최종 차단은 각 layout.tsx 의 서버 가드가 맡는다(여기서 중복하지 않는다).
  const response = NextResponse.next({ request });
  return reissued ? applyReissuedCookies(response, reissued) : response;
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
