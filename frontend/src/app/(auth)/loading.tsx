import { Loader } from '@/components/common';

/**
 * (auth) 세그먼트 공통 라우트 전환 폴백.
 *
 * projects/[projectId]/layout.tsx 가 서버에서 프로젝트 검증 fetch 를 기다리는 동안
 * 이 폴백이 뜬다 — 없으면 그 시간 동안 이전 화면이 그대로 멈춰 "죽은 것처럼" 보인다.
 */
export default function AuthLoading() {
  return (
    <div className="bg-bg-tertiary flex min-h-screen items-center justify-center">
      <Loader label="불러오는 중" />
    </div>
  );
}
