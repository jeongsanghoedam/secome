'use client';

import { Loader2 } from 'lucide-react';
import { useRouter, useSearchParams } from 'next/navigation';
import { useEffect, Suspense } from 'react';

function CallbackHandler() {
  const router = useRouter();
  const searchParams = useSearchParams();

  useEffect(() => {
    const processToken = async () => {
      const token = searchParams.get('accessToken');

      if (token) {
        // 쿼리 파라미터로 넘어온 토큰을 쿠키에 저장
        document.cookie = `accessToken=${token}; path=/; max-age=86400`; // 1일 유지
        
        try {
          const res = await fetch('/api/projects/me', {
            headers: {
              Authorization: `Bearer ${token}`
            }
          });
          
          if (res.ok) {
            const projects = await res.json();
            if (Array.isArray(projects) && projects.length > 0) {
              router.push(`/projects/${projects[0].projectId}/dashboard`);
              return;
            } else {
              router.push('/onboarding');
              return;
            }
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
    <div className="flex min-h-screen items-center justify-center bg-bg-tertiary p-4">
      <div className="flex w-full max-w-md flex-col items-center justify-center gap-4 rounded-md bg-bg-primary p-8 text-center shadow-card">
        <Loader2 className="h-8 w-8 animate-spin text-accent" />
        <p className="text-sm font-medium text-text-primary">로그인 처리 중...</p>
      </div>
    </div>
  );
}

export default function OAuthCallbackPage() {
  return (
    <Suspense fallback={
      <div className="flex min-h-screen items-center justify-center bg-bg-tertiary p-4">
        <Loader2 className="h-8 w-8 animate-spin text-accent" />
      </div>
    }>
      <CallbackHandler />
    </Suspense>
  );
}
