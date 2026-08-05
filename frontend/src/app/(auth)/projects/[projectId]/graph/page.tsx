'use client';

import dynamic from 'next/dynamic';
import { useParams } from 'next/navigation';

// 캔버스·window 에 기대는 라이브러리라 서버 렌더를 끈다 — ssr:false 없이는 빌드가 깨진다
const GraphView = dynamic(() => import('./components/GraphView'), { ssr: false });

export default function GraphPage() {
  const { projectId } = useParams<{ projectId: string }>();
  return <GraphView projectId={projectId} />;
}
