'use client';

import { DisconnectReason } from 'livekit-client';
import { useParams, useRouter } from 'next/navigation';
import { useMemo } from 'react';

import { Button, Loader, toast } from '@/components/common';
import { useLiveKitRoom } from '@/hooks/useLiveKitRoom';
import { useMeetingChat } from '@/hooks/useMeetingChat';
import { useMeetings } from '@/hooks/useMeetings';
import { ApiError } from '@/lib/api';
import { useJobWatchStore } from '@/store/useJobWatchStore';
import { useMeetingChatStore } from '@/store/useMeetingChatStore';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

import { ChatPanel } from './components/ChatPanel';
import { ChatPopupStack } from './components/ChatPopupStack';
import { ChatToggleButton } from './components/ChatToggleButton';
import { MeetingControlBar } from './components/MeetingControlBar';
import { MeetingHeader } from './components/MeetingHeader';
import { MeetingStage } from './components/MeetingStage';
import { RoomAudio } from './components/RoomAudio';

export default function MeetingRoomPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  // 회의가 끝나면 회의록 페이지로 — 방금 끝난 회의는 회의록이 아직 없으니 대화 로그 탭부터.
  const minutesPath = `/projects/${projectId}/minutes/${meetingId}?tab=transcript`;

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
    projectId,
    meetingTitle,
    initialMic,
    initialCam,
    onDisconnected: (reason) => {
      // 내가 건 disconnect(퇴장·회의 종료)는 각 핸들러가 목적지를 정한다 — 여기선 서버발 끊김만.
      if (reason === DisconnectReason.CLIENT_INITIATED) return;
      // 호스트가 회의를 종료하면 서버가 LiveKit 방을 삭제한다 → 참가자는 회의록 페이지로
      if (reason === DisconnectReason.ROOM_DELETED) {
        // 대화 로그 변환은 참가자에게도 기다릴 일이다 — 호스트만 알림을 받으면
        // 나머지는 로그가 준비된 걸 알 방법이 없다(호스트 쪽은 endMeeting 이 등록한다).
        useJobWatchStore
          .getState()
          .watch({ type: 'transcript', projectId, meetingId, label: meetingTitle });
        toast.info('호스트가 회의를 종료했어요. 대화 로그 변환이 끝나면 알려드릴게요.');
        router.replace(minutesPath);
        return;
      }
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
      // 종료 후 녹음 변환이 이어진다 — 얼마나 기다려야 하는지 알려 준다(완료는 벨로 온다)
      toast.success('회의를 종료했어요. 대화 로그 변환이 끝나면 알려드릴게요.');
      router.replace(minutesPath);
    } catch (error) {
      // 실패해도 나가버리면 호스트가 실패를 모르고, 그대로 아무도 재시도하지 않는다.
      // 종료는 멱등하므로(이미 선점된 회의는 곧바로 재시도된다) 방에 남겨 다시 누를 수 있게 한다.
      toast.error(
        error instanceof ApiError
          ? error.message
          : '회의를 종료하지 못했습니다. 잠시 후 다시 시도해 주세요.',
      );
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

  // 토큰 발급 + WebSocket 연결이 끝나기 전에는 빈 스테이지 대신 연결 중임을 보여준다
  if (!connected) {
    return (
      <div className="bg-stage-tile absolute inset-0 flex items-center justify-center">
        <div className="text-stage-on-dark flex flex-col items-center gap-3">
          <Loader className="text-stage-on-dark" />
          <span className="text-sm font-medium">회의에 연결하는 중...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="bg-bg-tertiary absolute inset-0 flex overflow-hidden">
      {/* 중앙 섹션 — 헤더 + 회의 컨텐츠. 메시지 패널이 열리면 이 섹션 전체가 밀린다. */}
      <div className="flex min-w-0 flex-1 flex-col overflow-hidden">
        <MeetingHeader
          meetingId={meetingId}
          title={meetingTitle}
          isHost={isHost}
          room={room}
          connected={connected}
          onEndMeeting={handleEndMeeting}
        />

        <div className="relative flex min-h-0 flex-1 flex-col overflow-hidden">
          {/* 원격 참가자 소리. 화면에 보이는 건 자동재생이 막혔을 때의 버튼뿐이다. */}
          <RoomAudio room={room} />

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

          {/* 패널이 닫힌 동안 온 메시지를 토글 버튼 위에 쌓아 보여준다 */}
          <ChatPopupStack projectId={projectId} />

          <MeetingStage participants={participants} />
        </div>
      </div>

      {/* 우측 메시지 섹션 — 화면 전체 높이. 닫혀 있어도 마운트를 유지해 스크롤·초안을 보존한다. */}
      <ChatPanel
        isOpen={isChatOpen}
        projectId={projectId}
        meetingId={meetingId}
        localIdentity={room?.localParticipant.identity ?? null}
        canChat={canChat}
        isSyncing={isSyncing}
        onSend={send}
        onClose={() => closeChat(false)}
      />
    </div>
  );
}
