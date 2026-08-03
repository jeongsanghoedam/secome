'use client';

import { useParams } from 'next/navigation';

import { Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { useChatRooms } from '@/hooks/useChatRooms';

import { ChatRoomView } from './components/ChatRoomView';

/** 프로젝트의 기본 채팅방. 방은 프로젝트마다 정확히 하나라 projectId 로 찾는다. */
export default function DefaultChatRoomPage() {
  const { projectId } = useParams<{ projectId: string }>();
  const { data: rooms, isLoading } = useChatRooms();

  const room = rooms?.find((r) => String(r.projectId) === projectId);

  let content: React.ReactNode;
  if (isLoading) {
    content = (
      <div className="flex h-full items-center justify-center">
        <Loader label="채팅방을 여는 중..." />
      </div>
    );
  } else if (!room) {
    content = (
      <div className="flex h-full items-center justify-center">
        <p className="text-text-secondary text-sm">이 프로젝트의 채팅방을 찾을 수 없습니다.</p>
      </div>
    );
  } else {
    // key: 다른 프로젝트의 채팅방으로 이동하면 스냅샷·버퍼를 통째로 리셋한다.
    content = <ChatRoomView key={room.chatRoomId} room={room} />;
  }

  return (
    <>
      <GlobalHeaderPortal slot="left">
        <h1 className="text-h3 truncate font-semibold">전체 채팅</h1>
      </GlobalHeaderPortal>
      {content}
    </>
  );
}
