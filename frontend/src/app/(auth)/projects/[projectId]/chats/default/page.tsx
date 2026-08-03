'use client';

import { useParams } from 'next/navigation';

import { Loader } from '@/components/common';
import { useChatRooms } from '@/hooks/useChatRooms';
import { useProjects } from '@/hooks/useProjects';

import { ChatRoomView } from './components/ChatRoomView';

/** 프로젝트의 기본 채팅방. 방은 프로젝트마다 정확히 하나라 projectId 로 찾는다. */
export default function DefaultChatRoomPage() {
  const { projectId } = useParams<{ projectId: string }>();
  const { data: rooms, isLoading } = useChatRooms();
  const { data: projects = [] } = useProjects();

  const room = rooms?.find((r) => String(r.projectId) === projectId);
  // 방 이름은 서버가 내려주지 않는다 — 프로젝트 목록에서 이름을 찾는 것이 계약이다.
  const projectName = projects.find((p) => String(p.projectId) === projectId)?.projectName;

  if (isLoading) {
    return (
      <div className="flex h-full items-center justify-center">
        <Loader label="채팅방을 여는 중..." />
      </div>
    );
  }

  if (!room) {
    return (
      <div className="flex h-full items-center justify-center">
        <p className="text-text-secondary text-sm">이 프로젝트의 채팅방을 찾을 수 없습니다.</p>
      </div>
    );
  }

  // key: 다른 프로젝트의 채팅방으로 이동하면 스냅샷·버퍼를 통째로 리셋한다.
  return <ChatRoomView key={room.chatRoomId} room={room} projectName={projectName} />;
}
