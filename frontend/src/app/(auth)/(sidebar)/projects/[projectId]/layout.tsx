import { notFound } from 'next/navigation';
import { cookies } from 'next/headers';

export default async function ProjectLayout({
  children,
  params,
}: {
  children: React.ReactNode;
  params: Promise<{ projectId: string }>;
}) {
  const resolvedParams = await params;
  const { projectId } = resolvedParams;
  
  const cookieStore = await cookies();
  const token = cookieStore.get('accessToken')?.value;

  try {
    // 로컬 개발 환경에서 MSW를 사용할 경우, 서버사이드(SSR) 환경에서는 MSW가 가로채지 못하고
    // 실제 백엔드로 요청이 가기 때문에 가짜 토큰으로 인해 401 Unauthorized가 발생합니다.
    // 따라서 MSW 모드일 때는 서버사이드 검증을 우회합니다.
    if (process.env.NEXT_PUBLIC_MSW === 'true' && process.env.NODE_ENV === 'development') {
      // 우회
    } else {
      const backendUrl = process.env.BACKEND_URL || 'http://localhost:3000';
      const res = await fetch(`${backendUrl}/api/projects/${projectId}`, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
        cache: 'no-store', 
      });

      if (!res.ok) {
        if (res.status === 404) {
          notFound();
        }
        // 권한 에러 시 로그인 페이지로 리다이렉트
        if (res.status === 401 || res.status === 403) {
          const { redirect } = await import('next/navigation');
          redirect('/login');
        }
      }
    }
  } catch (error) {
    // redirect()는 내부적으로 에러를 던지기 때문에 여기서 잡히면 다시 던져줘야 합니다.
    if (error instanceof Error && error.message === 'NEXT_REDIRECT') {
      throw error;
    }
    console.error('Failed to fetch project details:', error);
    notFound(); 
  }

  return <>{children}</>;
}
