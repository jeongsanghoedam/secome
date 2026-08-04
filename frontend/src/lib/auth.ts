/**
 * 인증 쿠키와 리이슈 엔드포인트의 단일 정의 지점.
 * 미들웨어(Edge)와 클라이언트(api.ts)가 같은 값을 봐야 하므로 여기 모아 둔다.
 * Node 전용 API 를 쓰지 않는다 — Edge 런타임에서 import 된다.
 */

/** 클라이언트가 읽어 Authorization 헤더에 싣는다. HttpOnly 가 아니다. */
export const ACCESS_TOKEN_COOKIE = 'accessToken';

/** 백엔드가 발급하는 HttpOnly 쿠키. JS 로는 읽을 수 없고 브라우저가 자동으로 싣는다. */
export const REFRESH_TOKEN_COOKIE = 'refreshToken';

/** 백엔드 context-path(`/api`) + `@RequestMapping("/auth")` + `/reissue`. */
export const REISSUE_PATH = '/api/auth/reissue';

/**
 * 만료 직전의 AT 로 요청을 보내 401 을 맞는 대신, 이 여유 시간 안에 들어오면 미리 갱신한다.
 * 서버·클라이언트 시계 오차와 요청 왕복 시간을 함께 흡수한다.
 */
export const REISSUE_SKEW_SECONDS = 60;

export interface TokenReissueResponse {
  accessToken: string;
  tokenType: string;
  /** AT 만료까지 남은 초. AT 쿠키의 Max-Age 로 그대로 쓴다. */
  expiresIn: number;
}

/** next.config.ts 의 rewrites 와 같은 기본값을 써야 프록시와 직접 호출이 같은 백엔드를 가리킨다. */
export function resolveBackendUrl(): string {
  return process.env.BACKEND_URL ?? 'https://i15e105.p.ssafy.io';
}

function decodeJwtPayload(token: string): Record<string, unknown> | null {
  const payload = token.split('.')[1];
  if (!payload) return null;

  try {
    const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
    return JSON.parse(atob(padded));
  } catch {
    return null;
  }
}

/**
 * AT 가 이미 만료됐거나 곧 만료되는지 본다.
 * exp 를 읽지 못하면 `false` — 만료로 단정하면 멀쩡한 토큰을 버리게 되므로,
 * 판단을 401 응답 경로에 맡긴다.
 */
export function isAccessTokenExpiring(token: string): boolean {
  const exp = decodeJwtPayload(token)?.exp;
  if (typeof exp !== 'number') return false;

  return exp * 1000 - Date.now() <= REISSUE_SKEW_SECONDS * 1000;
}

/** AT 쿠키 문자열. 클라이언트가 읽어야 해서 HttpOnly 를 붙이지 않는다. */
export function accessTokenCookieValue(accessToken: string, expiresIn: number): string {
  return `${ACCESS_TOKEN_COOKIE}=${accessToken}; path=/; max-age=${expiresIn}`;
}

/** 브라우저에서만 유효하다 — 서버에서는 항상 null 이다. */
export function readAccessTokenCookie(): string | null {
  if (typeof document === 'undefined') return null;

  const row = document.cookie.split('; ').find((it) => it.startsWith(`${ACCESS_TOKEN_COOKIE}=`));
  return row?.slice(ACCESS_TOKEN_COOKIE.length + 1) || null;
}

/** AT 의 남은 수명(초). exp 를 읽지 못하면 null. */
export function accessTokenRemainingSeconds(token: string | null): number | null {
  if (!token) return null;

  const exp = decodeJwtPayload(token)?.exp;
  if (typeof exp !== 'number') return null;

  return Math.floor(exp - Date.now() / 1000);
}

/** OAuth 콜백은 expiresIn 을 못 받으므로(쿼리에 accessToken 만 온다) exp 로 쿠키 수명을 맞춘다. */
export function accessTokenCookieFromToken(accessToken: string): string {
  const exp = decodeJwtPayload(accessToken)?.exp;
  const expiresIn =
    typeof exp === 'number' ? Math.max(0, Math.floor(exp - Date.now() / 1000)) : 1800;

  return accessTokenCookieValue(accessToken, expiresIn);
}
