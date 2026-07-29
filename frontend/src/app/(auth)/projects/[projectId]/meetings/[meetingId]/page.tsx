'use client';

import { useParams, useRouter } from 'next/navigation';
import { useMemo } from 'react';

import { Button } from '@/components/common';
import { useLiveKitRoom } from '@/hooks/useLiveKitRoom';
import { useMeetings } from '@/hooks/useMeetings';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

import { MeetingControlBar } from './components/MeetingControlBar';
import { MeetingHeader } from './components/MeetingHeader';
import { MeetingStage } from './components/MeetingStage';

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
    <div className="bg-bg-tertiary absolute inset-0 flex flex-col overflow-hidden">
      <MeetingHeader title={meetingTitle} isHost={isHost} onEndMeeting={handleEndMeeting} />

      {/* 메인 회의 섹션 */}
      <div className="relative flex-1 flex flex-col min-h-0 overflow-hidden">
        {/* 좌측 하단 연결 상태 오버레이 */}
        <div className="bg-bg-primary shadow-card pointer-events-none absolute bottom-6 left-6 z-20 flex items-center gap-2 rounded-full px-3 py-1.5">
          <span className={`h-2 w-2 rounded-full ${connected ? 'bg-success' : 'bg-warning'}`} />
          <span className="text-text-secondary text-xs">{connected ? '연결됨' : '연결 중...'}</span>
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

        <MeetingStage participants={participants} />
      </div>
    </div>
  );
}
