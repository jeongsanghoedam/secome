// /dev 배포처럼 basePath 밑에서 서빙될 때, 빌드 타임에 고정된 이 prefix를
// 직접 fetch 하는 모든 경로 앞에 붙여야 한다 (Next 의 basePath 는 자기 라우팅만 처리한다).
export const API_BASE_PATH = process.env.NEXT_PUBLIC_BASE_PATH ?? '';

export class ApiError extends Error {
  timestamp?: string;
  status?: number;
  code?: string;
  path?: string;

  constructor(errorData: any, fallbackStatus?: number) {
    super(errorData?.message || 'API request failed');
    this.name = 'ApiError';
    this.code = errorData?.code;
    this.status = errorData?.status ?? fallbackStatus;
    this.timestamp = errorData?.timestamp;
    this.path = errorData?.path;
  }
}

export const fetchApi = async <T>(url: string, options: RequestInit = {}): Promise<T> => {
  const token =
    typeof document !== 'undefined'
      ? document.cookie.split('accessToken=')[1]?.split(';')[0]
      : null;

  const headers = new Headers(options.headers);
  if (!headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  const response = await fetch(`${API_BASE_PATH}${url}`, {
    ...options,
    headers,
  });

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
    fetchApi<T>(url, { ...options, method: 'PATCH', body: JSON.stringify(body) }),
  delete: <T>(url: string, options?: RequestInit) =>
    fetchApi<T>(url, { ...options, method: 'DELETE' }),
};
