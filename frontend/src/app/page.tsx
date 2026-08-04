import Link from 'next/link';

export default function Home() {
  return (
    <main className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card w-full max-w-md rounded-md p-8 text-center">
        <h1 className="text-primary mb-2 text-2xl font-bold">SeCoMe</h1>
        <p className="text-text-secondary mb-8 text-sm">문서 기반 협업 도구 서비스</p>
        <Link
          href="/login"
          className="bg-btn-primary text-btn-primary-text block w-full rounded-md p-3 text-sm font-semibold hover:opacity-90"
        >
          로그인
        </Link>
      </div>
    </main>
  );
}
