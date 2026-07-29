'use client';

import { usePathname } from 'next/navigation';

import Sidebar from '@/components/sidebar/Sidebar';
import { useSidebarStore } from '@/store/useSidebarStore';

export function ClientSidebarLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const { isOpen } = useSidebarStore();
  const pathname = usePathname();
  const isProjectsRoute = pathname.startsWith('/projects');
  // 회의방(/projects/:pid/meetings/:mid)은 전체 화면 — 렌더 시점에 판별해야
  // 입장 시 사이드바가 깜빡이지 않고, 사용자가 수동으로 닫아둔 상태도 유지된다.
  const isMeetingRoom = /^\/projects\/[^/]+\/meetings\/[^/]+$/.test(pathname);
  const isDocumentWrite = /^\/projects\/[^/]+\/documents\/write$/.test(pathname);
  const shouldShow = isOpen && isProjectsRoute && !isMeetingRoom && !isDocumentWrite;

  return (
    <div className="flex min-h-screen bg-bg-tertiary overflow-hidden">
      {/* Sidebar - Fixed to the left */}
      {shouldShow && (
        <div className="fixed inset-y-0 left-0 z-50 w-64 bg-bg-secondary">
          <Sidebar />
        </div>
      )}
      
      {/* Main Content */}
      <div
        className={`flex grow flex-col transition-all duration-300 ${
          shouldShow ? 'pl-64' : 'pl-0'
        }`}
      >
        <main className="grow relative min-h-0 flex flex-col">
          {children}
        </main>
      </div>
    </div>
  );
}
