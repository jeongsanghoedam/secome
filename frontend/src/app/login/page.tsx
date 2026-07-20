import LoginCard from '@/components/auth/LoginCard';

// Next.js 15 App Router에서 searchParams를 다루기 위한 타입 정의
// page의 searchParams는 Promise로 처리될 수 있으므로, page 밖에서 읽을 경우 주의
// 여기서는 가장 간단하게 렌더링 시점에 searchParams를 받아올 수 있는 구조 사용.
// 하지만 searchParams를 사용하면 전체 페이지가 Dynamic Rendering으로 바뀜

export default async function LoginPage({
  searchParams,
}: {
  searchParams: Promise<{ [key: string]: string | string[] | undefined }>;
}) {
  const params = await searchParams;
  const error = params.error as string | undefined;

  return (
    <main className="flex min-h-screen items-center justify-center bg-bg-secondary px-4 py-8 sm:px-6 lg:px-8">
      <LoginCard error={error} />
    </main>
  );
}
