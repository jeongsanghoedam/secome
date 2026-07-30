'use client';

import { useRouter, useSearchParams } from 'next/navigation';
import { useEffect, Suspense } from 'react';

import { Loader } from '@/components/common';
import { api } from '@/lib/api';
import { accessTokenCookieFromToken } from '@/lib/auth';

function CallbackHandler() {
  const router = useRouter();
  const searchParams = useSearchParams();

  useEffect(() => {
    const processToken = async () => {
      const token = searchParams.get('accessToken');

      if (token) {
        // RT 는 로그인 시 백엔드가 HttpOnly 쿠키로 이미 내려줬다 — 여기서 다룰 게 없다.
        document.cookie = accessTokenCookieFromToken(token);

        try {
          // Token is already saved in the cookie above, so api.get will use it automatically.
          const projects = await api.get<any[]>('/api/projects/me');

          if (Array.isArray(projects) && projects.length > 0) {
            router.push(`/projects/${projects[0].projectId}/dashboard`);
            return;
          } else {
            router.push('/onboarding');
            return;
          }
        } catch (error) {
          console.error('Failed to fetch projects during callback:', error);
        }

        // API 호출 실패 등의 이유로 폴백
        router.push('/dashboard');
      } else {
        // 토큰이 없으면 로그인 페이지로 되돌려 보냄
        router.push('/login?error=access_denied');
      }
    };

    processToken();
  }, [router, searchParams]);

  return (
    <div className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card flex w-full max-w-md flex-col items-center justify-center gap-4 rounded-md p-8 text-center">
        <Loader size={32} label="로그인 처리 중..." />
      </div>
    </div>
  );
}

export default function OAuthCallbackPage() {
  return (
    <Suspense
      fallback={
        <div className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
          <Loader size={32} className="text-text-primary" />
        </div>
      }
    >
      <CallbackHandler />
    </Suspense>
  );
}
