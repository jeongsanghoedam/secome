'use client';

import { Camera, CameraOff, Mic, MicOff, Monitor, MonitorOff, PhoneOff } from 'lucide-react';

// 중앙 하단 플로팅 컨트롤 바 (마이크/카메라/화면공유/나가기)
export function MeetingControlBar({
  isMicOn,
  isCamOn,
  isScreenSharing,
  isHost,
  onToggleMic,
  onToggleCamera,
  onToggleScreenShare,
  onLeave,
}: {
  isMicOn: boolean;
  isCamOn: boolean;
  isScreenSharing: boolean;
  isHost: boolean;
  onToggleMic: () => void;
  onToggleCamera: () => void;
  onToggleScreenShare: () => void;
  onLeave: () => void;
}) {
  return (
    <div className="absolute bottom-0 inset-x-0 h-32 z-20 flex items-end justify-center pb-6 opacity-0 hover:opacity-100 transition-opacity duration-300">
      <div className="flex items-center gap-3 bg-[#1a1a1a]/80 backdrop-blur-md px-6 py-3 rounded-full border border-white/10 pointer-events-auto shadow-lg">
        {/* 마이크 */}
        <button
          onClick={onToggleMic}
          title={isMicOn ? '마이크 끄기' : '마이크 켜기'}
          className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
            isMicOn ? 'bg-white/15 hover:bg-white/25' : 'bg-red-500 hover:bg-red-600'
          }`}
        >
          {isMicOn ? (
            <Mic size={20} className="text-white" />
          ) : (
            <MicOff size={20} className="text-white" />
          )}
        </button>

        {/* 카메라 */}
        <button
          onClick={onToggleCamera}
          title={isCamOn ? '카메라 끄기' : '카메라 켜기'}
          className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
            isCamOn ? 'bg-white/15 hover:bg-white/25' : 'bg-white/10 hover:bg-white/20'
          }`}
        >
          {isCamOn ? (
            <Camera size={20} className="text-white" />
          ) : (
            <CameraOff size={20} className="text-white/50" />
          )}
        </button>

        {/* 화면 공유 (호스트 전용) */}
        {isHost && (
          <button
            onClick={onToggleScreenShare}
            title={isScreenSharing ? '화면 공유 중지' : '화면 공유'}
            className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
              isScreenSharing ? 'bg-green-500 hover:bg-green-600' : 'bg-white/10 hover:bg-white/20'
            }`}
          >
            {isScreenSharing ? (
              <Monitor size={20} className="text-white" />
            ) : (
              <MonitorOff size={20} className="text-white/50" />
            )}
          </button>
        )}

        {/* 나가기 */}
        <button
          onClick={onLeave}
          title="나가기"
          className="flex h-12 w-12 items-center justify-center rounded-full bg-red-500 transition-colors hover:bg-red-600"
        >
          <PhoneOff size={20} className="text-white" />
        </button>
      </div>
    </div>
  );
}
