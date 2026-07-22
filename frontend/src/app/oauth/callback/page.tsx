'use client';

import { useRouter, useSearchParams } from 'next/navigation';
import { useEffect, Suspense } from 'react';

function CallbackHandler() {
  const router = useRouter();
  const searchParams = useSearchParams();

  useEffect(() => {
    const token = searchParams.get('accessToken');

    if (token) {
      // 쿼리 파라미터로 넘어온 토큰을 쿠키에 저장
      document.cookie = `accessToken=${token}; path=/; max-age=86400`; // 1일 유지
      router.push('/dashboard');
    } else {
      // 토큰이 없으면 로그인 페이지로 되돌려 보냄
      router.push('/login?error=access_denied');
    }
  }, [router, searchParams]);

  return (
    <div className="flex min-h-screen items-center justify-center bg-bg-tertiary p-4">
      <div className="w-full max-w-md rounded-md bg-bg-primary p-8 text-center shadow-card">로그인 처리 중...</div>
    </div>
  );
}

export default function OAuthCallbackPage() {
  return (
    <Suspense fallback={<div className="flex min-h-screen items-center justify-center">Loading...</div>}>
      <CallbackHandler />
    </Suspense>
  );
}
