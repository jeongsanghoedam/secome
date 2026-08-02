'use client';

import { Mic, MicOff, PhoneOff } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { useLiveKitRoom } from '@/hooks/useLiveKitRoom';

export default function MeetingPage() {
  const { meetingId } = useParams<{ meetingId: string }>();
  const router = useRouter();
  const { connected, participants, isMicOn, toggleMic, leave, error } = useLiveKitRoom(meetingId);

  const handleLeave = () => {
    leave();
    router.back();
  };

  // 회의 스테이지는 라이트 테마의 유일한 다크 표면 예외 — 색은 전부 stage-* 토큰을 쓴다
  if (error) {
    return (
      <div className="bg-stage-tile flex min-h-screen items-center justify-center">
        <p className="text-error">{error}</p>
      </div>
    );
  }

  return (
    <div className="bg-stage-tile relative flex min-h-screen flex-col">
      {/* 헤더 */}
      <div className="text-stage-on-dark-muted flex h-12 items-center px-4 text-sm font-semibold">
        {connected ? '🟢 연결됨' : '🟡 연결 중...'}
        <span className="text-stage-on-dark ml-2">음성 회의</span>
      </div>

      {/* 참가자 그리드 */}
      <div className="flex flex-1 flex-wrap content-start gap-3 p-4">
        {participants.map((p) => (
          <div
            key={p.identity}
            className="bg-stage-tile-empty flex h-32 w-40 flex-col items-center justify-center rounded-lg"
          >
            <div className="bg-stage-overlay text-stage-on-dark flex h-12 w-12 items-center justify-center rounded-full text-lg font-bold">
              {p.identity?.[0]?.toUpperCase() ?? '?'}
            </div>
            <span className="text-stage-on-dark-muted mt-2 text-xs">{p.identity}</span>
          </div>
        ))}
        {participants.length === 0 && (
          <p className="text-stage-on-dark-muted text-sm">참가자를 기다리는 중...</p>
        )}
      </div>

      {/* 플로팅 컨트롤 */}
      <div className="fixed bottom-6 left-1/2 flex -translate-x-1/2 gap-3">
        <button
          onClick={toggleMic}
          className={`text-stage-on-dark flex h-12 w-12 items-center justify-center rounded-full ${isMicOn ? 'bg-stage-tile-empty hover:opacity-90' : 'bg-error hover:opacity-90'}`}
        >
          {isMicOn ? <Mic size={20} /> : <MicOff size={20} />}
        </button>
        <button
          onClick={handleLeave}
          className="bg-error text-stage-on-dark flex h-12 w-12 items-center justify-center rounded-full hover:opacity-90"
        >
          <PhoneOff size={20} />
        </button>
      </div>
    </div>
  );
}
