import {
  ACCESS_TOKEN_COOKIE,
  REISSUE_PATH,
  accessTokenCookieValue,
  readAccessTokenCookie,
  type TokenReissueResponse,
} from './auth';

// /dev 배포처럼 basePath 밑에서 서빙될 때, 빌드 타임에 고정된 이 prefix를
// 직접 fetch 하는 모든 경로 앞에 붙여야 한다 (Next 의 basePath 는 자기 라우팅만 처리한다).
export const API_BASE_PATH = process.env.NEXT_PUBLIC_BASE_PATH ?? '';

export class ApiError extends Error {
  timestamp?: string;
  status?: number;
  code?: string;
  path?: string;

  constructor(errorData: any, fallbackStatus?: number) {
    super(errorData?.message || 'API 요청에 실패했습니다.');
    this.name = 'ApiError';
    this.code = errorData?.code;
    this.status = errorData?.status ?? fallbackStatus;
    this.timestamp = errorData?.timestamp;
    this.path = errorData?.path;
  }
}

/**
 * 진행 중인 리이슈 요청. 동시에 두 번 부르지 않기 위한 단일 비행(single-flight) 래치다.
 *
 * 백엔드는 RT 를 회전(rotate)시키면서 이전 RT 를 즉시 무효화한다(member_id UNIQUE).
 * 401 을 맞은 요청이 3개면 리이슈도 3번 나가고, 먼저 도착한 하나만 성공한 뒤
 * 나머지는 이미 회전된 RT 를 들고 가 401 을 맞아 멀쩡한 세션이 로그아웃된다.
 * 따라서 중복 제거는 최적화가 아니라 정확성 요건이다.
 */
let inflightReissue: Promise<boolean> | null = null;

export const requestReissue = (): Promise<boolean> => {
  if (inflightReissue) return inflightReissue;

  inflightReissue = (async () => {
    try {
      // RT 은 HttpOnly 쿠키라 브라우저가 자동으로 싣는다 — Body 가 필요 없다.
      const response = await fetch(`${API_BASE_PATH}${REISSUE_PATH}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
      });
      if (!response.ok) return false;

      const body = (await response.json().catch(() => null)) as TokenReissueResponse | null;
      if (!body?.accessToken) return false;

      document.cookie = accessTokenCookieValue(body.accessToken, body.expiresIn);
      return true;
    } catch {
      return false;
    }
  })();

  // 성공이든 실패든 래치를 풀어, 다음 만료 때 다시 갱신할 수 있게 한다.
  return inflightReissue.finally(() => {
    inflightReissue = null;
  });
};

/** RT 까지 죽은 상태 — 남은 토큰을 버리고 재로그인 플로우로 보낸다. */
const forceRelogin = () => {
  document.cookie = `${ACCESS_TOKEN_COOKIE}=; Max-Age=0; path=/`;
  if (!window.location.pathname.startsWith(`${API_BASE_PATH}/login`)) {
    window.location.href = `${API_BASE_PATH}/login`;
  }
};

export const fetchApi = async <T>(
  url: string,
  options: RequestInit = {},
  /** 재시도로 들어온 호출인지. 401 → 리이슈 → 재시도는 딱 한 번만 한다. */
  isRetry = false,
): Promise<T> => {
  const token = readAccessTokenCookie();

  const headers = new Headers(options.headers);
  // FormData 는 Content-Type 을 우리가 정하면 안 된다 — 브라우저가 multipart 경계(boundary)를
  // 붙여야 하고, 직접 지정하면 경계가 빠져 서버가 파트를 읽지 못한다.
  if (!headers.has('Content-Type') && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }

  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_BASE_PATH}${url}`, {
    ...options,
    headers,
  });

  // AT 만료(401) → RT 로 갱신 → 원래 요청 재시도.
  // 미들웨어는 matcher 가 /api 를 제외하므로 이 경로를 못 잡는다. 여기서 처리해야 한다.
  if (
    response.status === 401 &&
    !isRetry &&
    url !== REISSUE_PATH &&
    typeof document !== 'undefined'
  ) {
    if (await requestReissue()) {
      // options.body 는 문자열이라 스트림 소비 없이 그대로 재사용된다.
      return fetchApi<T>(url, options, true);
    }
    forceRelogin();
  }

  if (!response.ok) {
    const errorData = await response.json().catch(() => null);
    throw new ApiError(errorData || {}, response.status);
  }

  // Handle empty responses
  if (response.status === 204) {
    return {} as T;
  }

  const text = await response.text();
  return text ? JSON.parse(text) : ({} as T);
};

export const api = {
  get: <T>(url: string, options?: RequestInit) => fetchApi<T>(url, { ...options, method: 'GET' }),
  post: <T>(url: string, body?: any, options?: RequestInit) =>
    fetchApi<T>(url, { ...options, method: 'POST', body: JSON.stringify(body) }),
  put: <T>(url: string, body?: any, options?: RequestInit) =>
    fetchApi<T>(url, { ...options, method: 'PUT', body: JSON.stringify(body) }),
  patch: <T>(url: string, body?: any, options?: RequestInit) =>
    fetchApi<T>(url, {
      ...options,
      method: 'PATCH',
      // FormData 는 그대로 실어야 한다 — stringify 하면 "[object FormData]" 가 나간다
      body: body instanceof FormData ? body : JSON.stringify(body),
    }),
  delete: <T>(url: string, options?: RequestInit) =>
    fetchApi<T>(url, { ...options, method: 'DELETE' }),
};
