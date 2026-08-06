'use client';

import { Bot } from 'lucide-react';
import { usePathname } from 'next/navigation';
import { useState } from 'react';

import ChatRuntime from '@/components/chat/ChatRuntime';
import ChatbotDock from '@/components/chatbot/ChatbotDock';
import { Tooltip } from '@/components/common';
import ProjectMemberStack from '@/components/layout/ProjectMemberStack';
import JobWatcher from '@/components/notification/JobWatcher';
import NotificationBell from '@/components/notification/NotificationBell';
import Sidebar from '@/components/sidebar/Sidebar';
import { useSidebarStore } from '@/store/useSidebarStore';

export function ClientSidebarLayout({ children }: { children: React.ReactNode }) {
  const { isOpen } = useSidebarStore();
  const pathname = usePathname();
  const isProjectsRoute = pathname.startsWith('/projects');
  // 회의방(/projects/:pid/meetings/:mid)은 전체 화면 — 렌더 시점에 판별해야
  // 입장 시 사이드바가 깜빡이지 않고, 사용자가 수동으로 닫아둔 상태도 유지된다.
  const isMeetingRoom = /^\/projects\/[^/]+\/meetings\/[^/]+$/.test(pathname);
  const isDocumentWrite = /^\/projects\/[^/]+\/documents\/write$/.test(pathname);
  const shouldShow = isOpen && isProjectsRoute && !isMeetingRoom && !isDocumentWrite;
  // 헤더는 사이드바 수동 닫힘과 무관하게 유지한다 — 페이지들이 제목·액션을 여기에 올린다.
  const showHeader = isProjectsRoute && !isMeetingRoom && !isDocumentWrite;
  // 챗봇은 프로젝트 문서를 근거로 답하므로 프로젝트 컨텍스트가 있는 화면에서만 띄운다.
  const projectId = pathname.match(/\/projects\/(\d+)/)?.[1];
  // 열기 버튼(헤더)과 패널(우측 섹션)이 떨어져 있어 열림 상태는 여기서 든다.
  const [isChatbotOpen, setChatbotOpen] = useState(false);

  return (
    // h-screen(min-h 아님): 뷰포트에 고정된 앱쉘. 스크롤은 main 안에서만 일어나
    // 헤더·사이드바가 항상 제자리에 남는다.
    // 메인 섹션은 노션처럼 헤더·바디가 한 장의 흰 표면(00)이다 — 캔버스(02)를 깔지 않는다.
    <div className="bg-bg-primary flex h-screen overflow-hidden">
      {/* 화면 없는 전역 채팅 배선 — 어느 페이지에 있든 배지·벨이 실시간으로 갱신된다 */}
      <ChatRuntime />
      {/* 화면 없는 전역 작업 감시 — 회의록·문서 갱신·대화 로그가 끝나면
          다른 페이지에 있어도 토스트·벨·OS 알림으로 알린다 */}
      <JobWatcher />

      {/* Sidebar - Fixed to the left */}
      {shouldShow && (
        <div className="bg-bg-secondary fixed inset-y-0 left-0 z-50 w-64">
          <Sidebar />
        </div>
      )}

      {/* 사이드바(좌측 섹션) 오른쪽: 메인 섹션 + 우측 섹션이 나란히 놓이는 행 */}
      <div className={`flex grow transition-all duration-300 ${shouldShow ? 'pl-64' : 'pl-0'}`}>
        {/* ── 메인 섹션: 헤더 + 콘텐츠 ── */}
        <div className="flex min-w-0 grow flex-col">
          {/* 전역 헤더 (--topbar-height=48px). 회의방·문서 작성 화면에서는 숨긴다.
              페이지가 GlobalHeaderPortal 로 제목·브레드크럼(left)과 액션 버튼(actions)을 채운다 */}
          {showHeader && (
            <header className="bg-bg-primary border-border flex h-12 shrink-0 items-center justify-between gap-4 border-b px-6">
              <div id="global-header-left" className="flex min-w-0 flex-1 items-center gap-2" />
              <div className="flex shrink-0 items-center gap-2">
                <div id="global-header-actions" className="flex items-center gap-2" />
                {/* 우측 고정 순서: 멤버 프로필 목록 → 알림 벨 → AI 어시스턴트 */}
                {projectId && <ProjectMemberStack projectId={projectId} />}
                <NotificationBell />
                {projectId && (
                  <Tooltip content="AI 어시스턴트" position="bottom">
                    <button
                      type="button"
                      onClick={() => setChatbotOpen((prev) => !prev)}
                      aria-label="AI 어시스턴트"
                      aria-expanded={isChatbotOpen}
                      className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-8 w-8 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
                    >
                      <Bot size={18} />
                    </button>
                  </Tooltip>
                )}
              </div>
            </header>
          )}
          {/* 자체 스크롤 영역이 없는 페이지도 여기서 스크롤된다 — 헤더는 위에 고정 */}
          <main className="relative flex min-h-0 grow flex-col overflow-y-auto">{children}</main>
        </div>

        {/* ── 우측 섹션: AI 어시스턴트 (메인 섹션의 형제 — 헤더 포함 전체 높이를 차지) ──
            key: 프로젝트가 바뀌면 대화를 통째로 리셋한다 (질문이 프로젝트 스코프라서) */}
        {showHeader && projectId && (
          <ChatbotDock
            key={projectId}
            projectId={projectId}
            isOpen={isChatbotOpen}
            onClose={() => setChatbotOpen(false)}
          />
        )}
      </div>
    </div>
  );
}
