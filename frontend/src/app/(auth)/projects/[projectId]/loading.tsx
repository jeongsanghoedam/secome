import { Loader } from '@/components/common';

/**
 * 프로젝트 하위 라우트(대시보드·문서·회의…) 전환 폴백.
 * 사이드바 레이아웃은 유지된 채 콘텐츠 영역만 로더로 바뀐다 —
 * 개별 세그먼트에 loading.tsx 가 없으면 전부 여기로 떨어진다.
 */
export default function ProjectLoading() {
  return (
    <div className="bg-bg-tertiary flex h-full min-h-screen flex-1 items-center justify-center">
      <Loader label="불러오는 중" />
    </div>
  );
}
