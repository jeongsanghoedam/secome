'use client';

import dynamic from 'next/dynamic';

// 캔버스·window 에 기대는 라이브러리라 서버 렌더를 끈다 — ssr:false 없이는 빌드가 깨진다
const GraphView = dynamic(() => import('../../graph/components/GraphView'), { ssr: false });

/** 화면 전체 다이얼로그 안에서 그래프 뷰를 렌더링한다 — dialog.open({ fullscreen: true }) 전용 */
export function GraphDialog({ projectId }: { projectId: string }) {
  return (
    <div className="min-h-0 w-full flex-1">
      <GraphView projectId={projectId} />
    </div>
  );
}
