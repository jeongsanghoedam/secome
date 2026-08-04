'use client';

import { useEffect } from 'react';

import { useMemberNames } from '@/hooks/useMemberNames';
import { ChatEntry, useMeetingChatStore } from '@/store/useMeetingChatStore';

import { EmojiBurst, isEmojiOnly } from './EmojiSendButton';

/** 팝업 하나가 화면에 머무는 시간 */
const POPUP_TTL_MS = 6000;

function ChatPopup({ entry, senderName }: { entry: ChatEntry; senderName: string }) {
  const dismissPopup = useMeetingChatStore((state) => state.dismissPopup);
  const setOpen = useMeetingChatStore((state) => state.setOpen);

  // zustand 액션은 참조가 고정이라 타이머가 리렌더로 초기화되지 않는다.
  useEffect(() => {
    const timer = setTimeout(() => dismissPopup(entry.id), POPUP_TTL_MS);
    return () => clearTimeout(timer);
  }, [entry.id, dismissPopup]);

  // 이모지 하나짜리 반응은 말이 아니라 제스처다 — 이름 없이 정사각형 말풍선에 크게 담고,
  // 도착하는 순간 같은 이모지가 솟아오른다
  if (isEmojiOnly(entry.body)) {
    return (
      <button
        onClick={() => setOpen(true)}
        title="메시지 열기"
        className="bg-bg-primary shadow-dropdown animate-fade-slide hover:bg-bg-hover pointer-events-auto relative flex h-14 w-14 items-center justify-center self-end rounded-[var(--radius-md)] text-2xl transition-colors"
      >
        {entry.body}
        <EmojiBurst emoji={entry.body} className="left-1/2" />
      </button>
    );
  }

  return (
    <button
      onClick={() => setOpen(true)}
      title="메시지 열기"
      className="bg-bg-primary shadow-dropdown animate-fade-slide hover:bg-bg-hover pointer-events-auto w-full rounded-[var(--radius-md)] px-3 py-2 text-left transition-colors"
    >
      <span className="text-text-primary block text-xs font-semibold">{senderName}</span>
      {/* 긴 메시지는 두 줄에서 자른다 — 전문은 패널에서 본다 */}
      <span className="text-text-secondary line-clamp-2 block text-xs break-words">
        {entry.body}
      </span>
    </button>
  );
}

/**
 * 패널이 닫힌 동안 온 메시지를 토글 버튼 위에 쌓는다.
 *
 * 배열 순서(오래된 것 → 최신) + 아래 고정이라 새 항목이 붙으면 위로 자란다.
 * z-30 — 컨트롤 바의 hover 영역(하단 128px)보다 위여야 클릭이 먹는다.
 */
export function ChatPopupStack({ projectId }: { projectId: string }) {
  const popups = useMeetingChatStore((state) => state.popups);
  const displayName = useMemberNames(projectId);

  if (popups.length === 0) return null;

  return (
    <div className="pointer-events-none absolute right-6 bottom-20 z-30 flex w-64 flex-col gap-2">
      {popups.map((entry) => (
        <ChatPopup key={entry.id} entry={entry} senderName={displayName(entry.senderId)} />
      ))}
    </div>
  );
}
