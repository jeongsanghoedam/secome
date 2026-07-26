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
        // 쿼리 파라미터로 넘어온 토큰을 디코딩하여 만료 시간 계산 후 쿠키에 저장
        try {
          const payloadBase64 = token.split('.')[1];
          const decodedPayload = JSON.parse(
            atob(payloadBase64.replace(/-/g, '+').replace(/_/g, '/')),
          );

          if (decodedPayload.exp) {
            const expiresDate = new Date(decodedPayload.exp * 1000);
            document.cookie = `accessToken=${token}; path=/; expires=${expiresDate.toUTCString()}`;
          } else {
            document.cookie = `accessToken=${token}; path=/; max-age=86400`; // 1일 유지 (기본값)
          }
        } catch (e) {
          console.error('Failed to parse JWT payload', e);
          document.cookie = `accessToken=${token}; path=/; max-age=86400`;
        }

        try {
          const res = await fetch('/api/projects/me', {
            headers: {
              Authorization: `Bearer ${token}`,
            },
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
    <div className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card flex w-full max-w-md flex-col items-center justify-center gap-4 rounded-md p-8 text-center">
        <Loader2 className="text-accent h-8 w-8 animate-spin" />
        <p className="text-text-primary text-sm font-medium">로그인 처리 중...</p>
      </div>
    </div>
  );
}

export default function OAuthCallbackPage() {
  return (
    <Suspense
      fallback={
        <div className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
          <Loader2 className="text-accent h-8 w-8 animate-spin" />
        </div>
      }
    >
      <CallbackHandler />
    </Suspense>
  );
}
