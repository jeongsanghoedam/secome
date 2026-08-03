'use client';

import { usePathname } from 'next/navigation';

import ChatBell from '@/components/chat/ChatBell';
import ChatRuntime from '@/components/chat/ChatRuntime';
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
      {/* 화면 없는 전역 채팅 배선 — 어느 페이지에 있든 배지·벨이 실시간으로 갱신된다 */}
      <ChatRuntime />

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

      {/* 우하단 플로팅 알림 벨 — 회의방·문서 작성처럼 크롬을 숨기는 화면에서는 함께 숨긴다 */}
      {shouldShow && (
        <div className="fixed right-6 bottom-6 z-40">
          <ChatBell />
        </div>
      )}
    </div>
  );
}
