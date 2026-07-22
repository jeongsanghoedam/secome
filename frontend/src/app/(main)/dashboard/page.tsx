'use client';

import { useRouter } from 'next/navigation';

export default function DashboardPage() {
  const router = useRouter();

  const handleLogout = async () => {
    // 쿠키 제거 (이름이 accessToken인 경우)
    document.cookie = 'accessToken=; Max-Age=0; path=/';
    // 추가적으로 세션 쿠키 등 백엔드에서 설정한 쿠키 이름이 있다면 함께 지워줍니다.

    // 백엔드 로그아웃 API 호출
    try {
      await fetch('/api/auth/logout', { method: 'POST' });
    } catch (e) {
      console.error('Logout API failed', e);
    }

    // 로그인 페이지로 리다이렉트
    router.push('/login');
  };

  return (
    <main className="flex min-h-screen items-center justify-center bg-bg-tertiary p-4">
      <div className="w-full max-w-md rounded-md bg-bg-primary p-8 text-center shadow-card">
        <h1 className="mb-8 text-3xl font-bold text-primary">Success!</h1>
        <button
          onClick={handleLogout}
          className="w-full rounded-md bg-error p-3 text-sm font-semibold text-white hover:bg-error/90"
        >
          Logout
        </button>
      </div>
    </main>
  );
}
