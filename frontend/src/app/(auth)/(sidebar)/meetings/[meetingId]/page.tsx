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

  if (error) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#1a1a1a]">
        <p className="text-red-400">{error}</p>
      </div>
    );
  }

  return (
    <div className="relative flex min-h-screen flex-col bg-[#1a1a1a]">
      {/* 헤더 */}
      <div className="flex h-12 items-center px-4 text-sm font-semibold text-white/70">
        {connected ? '🟢 연결됨' : '🟡 연결 중...'}
        <span className="ml-2 text-white">음성 회의</span>
      </div>

      {/* 참가자 그리드 */}
      <div className="flex flex-1 flex-wrap content-start gap-3 p-4">
        {participants.map((p) => (
          <div
            key={p.identity}
            className="flex h-32 w-40 flex-col items-center justify-center rounded-lg bg-[#2a2a2a]"
          >
            <div className="flex h-12 w-12 items-center justify-center rounded-full bg-[#3a3a3a] text-lg font-bold text-white">
              {p.identity?.[0]?.toUpperCase() ?? '?'}
            </div>
            <span className="mt-2 text-xs text-white/70">{p.identity}</span>
          </div>
        ))}
        {participants.length === 0 && (
          <p className="text-sm text-white/40">참가자를 기다리는 중...</p>
        )}
      </div>

      {/* 플로팅 컨트롤 */}
      <div className="fixed bottom-6 left-1/2 flex -translate-x-1/2 gap-3">
        <button
          onClick={toggleMic}
          className={`flex h-12 w-12 items-center justify-center rounded-full ${isMicOn ? 'bg-white/20 hover:bg-white/30' : 'bg-red-500 hover:bg-red-600'}`}
        >
          {isMicOn ? <Mic size={20} className="text-white" /> : <MicOff size={20} className="text-white" />}
        </button>
        <button
          onClick={handleLeave}
          className="flex h-12 w-12 items-center justify-center rounded-full bg-red-500 hover:bg-red-600"
        >
          <PhoneOff size={20} className="text-white" />
        </button>
      </div>
    </div>
  );
}
