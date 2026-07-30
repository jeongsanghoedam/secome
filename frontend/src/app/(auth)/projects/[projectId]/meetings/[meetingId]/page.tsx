'use client';

import { useParams, useRouter } from 'next/navigation';
import { useMemo } from 'react';

import { Button } from '@/components/common';
import { useLiveKitRoom } from '@/hooks/useLiveKitRoom';
import { useMeetingChat } from '@/hooks/useMeetingChat';
import { useMeetings } from '@/hooks/useMeetings';
import { useMeetingChatStore } from '@/store/useMeetingChatStore';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

import { ChatPanel } from './components/ChatPanel';
import { ChatToggleButton } from './components/ChatToggleButton';
import { MeetingControlBar } from './components/MeetingControlBar';
import { MeetingHeader } from './components/MeetingHeader';
import { MeetingStage } from './components/MeetingStage';
import { RoomAudio } from './components/RoomAudio';

export default function MeetingRoomPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  const { isMicOn: initialMic, isCamOn: initialCam } = useMeetingSettingsStore();

  // 회의 제목은 회의 목록 캐시에서 가져온다 (사이드바·entry 페이지와 동일 쿼리)
  const { data: meetings = [] } = useMeetings(projectId);
  const meetingTitle = useMemo(
    () => meetings.find((m) => String(m.id) === meetingId)?.title,
    [meetings, meetingId],
  );

  const {
    room,
    connected,
    participants,
    isMicOn,
    isCamOn,
    isScreenSharing,
    toggleMic,
    toggleCamera,
    toggleScreenShare,
    leave,
    endMeeting,
    error,
    role,
  } = useLiveKitRoom(meetingId, {
    initialMic,
    initialCam,
    onDisconnected: () => {
      // 호스트가 종료하거나 강제 종료 시 Entry 페이지로 이동
      router.replace(`/projects/${projectId}/meetings/${meetingId}/entry`);
    },
  });

  const isHost = role === 'HOST';

  // 인스턴트 메시지는 입장 이후 LiveKit 데이터 채널로만 오간다 (백엔드 관여 없음)
  const { send, canChat, isSyncing } = useMeetingChat(room, connected, meetingId);
  const isChatOpen = useMeetingChatStore((state) => state.isOpen);
  const closeChat = useMeetingChatStore((state) => state.setOpen);

  const handleLeave = () => {
    leave();
    router.replace(`/projects/${projectId}/meetings/${meetingId}/entry`);
  };

  const handleEndMeeting = async () => {
    try {
      await endMeeting();
      router.replace(`/projects/${projectId}/dashboard`);
    } catch {
      // 오류 시에도 dashboard로 이동
      router.replace(`/projects/${projectId}/dashboard`);
    }
  };

  if (error) {
    return (
      <div className="bg-bg-tertiary flex min-h-full items-center justify-center">
        <div className="text-center">
          <p className="text-error mb-4 text-sm">{error}</p>
          <Button variant="outline" onClick={() => router.back()}>
            돌아가기
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-bg-tertiary absolute inset-0 flex overflow-hidden">
      {/* 중앙 섹션 — 헤더 + 회의 컨텐츠. 메시지 패널이 열리면 이 섹션 전체가 밀린다. */}
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
        <MeetingHeader title={meetingTitle} isHost={isHost} onEndMeeting={handleEndMeeting} />

        <div className="relative flex min-h-0 flex-1 flex-col overflow-hidden">
          {/* 원격 참가자 소리. 화면에 보이는 건 자동재생이 막혔을 때의 버튼뿐이다. */}
          <RoomAudio room={room} />

          {/* 좌측 하단 연결 상태 오버레이 */}
          <div className="bg-bg-primary shadow-card pointer-events-none absolute bottom-6 left-6 z-20 flex items-center gap-2 rounded-full px-3 py-1.5">
            <span className={`h-2 w-2 rounded-full ${connected ? 'bg-success' : 'bg-warning'}`} />
            <span className="text-text-secondary text-xs">
              {connected ? '연결됨' : '연결 중...'}
            </span>
          </div>

          <MeetingControlBar
            isMicOn={isMicOn}
            isCamOn={isCamOn}
            isScreenSharing={isScreenSharing}
            isHost={isHost}
            onToggleMic={toggleMic}
            onToggleCamera={toggleCamera}
            onToggleScreenShare={toggleScreenShare}
            onLeave={handleLeave}
          />

          <ChatToggleButton />

          <MeetingStage participants={participants} />
        </div>
      </div>

      {/* 우측 메시지 섹션 — 화면 전체 높이. 닫혀 있어도 마운트를 유지해 스크롤·초안을 보존한다. */}
      <ChatPanel
        isOpen={isChatOpen}
        projectId={projectId}
        localIdentity={room?.localParticipant.identity ?? null}
        canChat={canChat}
        isSyncing={isSyncing}
        onSend={send}
        onClose={() => closeChat(false)}
      />
    </div>
  );
}
