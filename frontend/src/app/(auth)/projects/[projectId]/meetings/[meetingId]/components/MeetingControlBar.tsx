'use client';

import { Camera, CameraOff, Mic, MicOff, Monitor, MonitorOff, PhoneOff } from 'lucide-react';
import { ReactNode } from 'react';

// 컨트롤 버튼의 시각 상태
// - active: 기능 켜짐 (마이크 on, 카메라 on)
// - idle: 기능 꺼짐 (누르면 켜짐)
// - danger: 마이크 off·나가기처럼 주의가 필요한 상태
// - success: 화면 공유 중
type ControlTone = 'active' | 'idle' | 'danger' | 'success';

const toneClass: Record<ControlTone, string> = {
  active: 'bg-bg-active text-text-primary hover:bg-bg-hover',
  idle: 'bg-bg-secondary text-text-muted hover:bg-bg-hover hover:text-text-secondary',
  danger: 'bg-btn-danger text-btn-danger-text hover:opacity-90',
  success: 'bg-success text-btn-primary-text hover:opacity-90',
};

function ControlButton({
  tone,
  title,
  onClick,
  children,
}: {
  tone: ControlTone;
  title: string;
  onClick: () => void;
  children: ReactNode;
}) {
  return (
    <button
      onClick={onClick}
      title={title}
      className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${toneClass[tone]}`}
    >
      {children}
    </button>
  );
}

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
    <div className="absolute inset-x-0 bottom-0 z-20 flex h-32 items-end justify-center pb-6 opacity-0 transition-opacity duration-300 hover:opacity-100">
      <div className="bg-bg-primary/90 border-border shadow-card pointer-events-auto flex items-center gap-3 rounded-full border px-6 py-3 backdrop-blur-md">
        {/* 마이크 */}
        <ControlButton
          tone={isMicOn ? 'active' : 'danger'}
          title={isMicOn ? '마이크 끄기' : '마이크 켜기'}
          onClick={onToggleMic}
        >
          {isMicOn ? <Mic size={20} /> : <MicOff size={20} />}
        </ControlButton>

        {/* 카메라 */}
        <ControlButton
          tone={isCamOn ? 'active' : 'idle'}
          title={isCamOn ? '카메라 끄기' : '카메라 켜기'}
          onClick={onToggleCamera}
        >
          {isCamOn ? <Camera size={20} /> : <CameraOff size={20} />}
        </ControlButton>

        {/* 화면 공유 (호스트 전용) */}
        {isHost && (
          <ControlButton
            tone={isScreenSharing ? 'success' : 'idle'}
            title={isScreenSharing ? '화면 공유 중지' : '화면 공유'}
            onClick={onToggleScreenShare}
          >
            {isScreenSharing ? <Monitor size={20} /> : <MonitorOff size={20} />}
          </ControlButton>
        )}

        {/* 나가기 */}
        <ControlButton tone="danger" title="나가기" onClick={onLeave}>
          <PhoneOff size={20} />
        </ControlButton>
      </div>
    </div>
  );
}
