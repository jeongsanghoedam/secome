'use client';

import { Mic, MicOff, Monitor, MonitorOff, PhoneOff, Video, VideoOff } from 'lucide-react';
import { ReactNode, useEffect, useState } from 'react';

import { Tooltip } from '@/components/common';

// 컨트롤 버튼의 시각 상태
// - active: 기능 켜짐 (마이크 on, 카메라 on)
// - idle: 켜고 끄는 게 상태 이상을 뜻하지 않는 기능이 꺼진 상태 (화면 공유)
// - danger: 마이크·카메라 off·나가기처럼 주의가 필요한 상태
// - success: 화면 공유 중
type ControlTone = 'active' | 'idle' | 'danger' | 'success';

/** 첫 입장 안내가 화면에 머무는 시간 */
const HINT_DURATION_MS = 5000;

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
    <Tooltip content={title}>
      <button
        onClick={onClick}
        aria-label={title}
        className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${toneClass[tone]}`}
      >
        {children}
      </button>
    </Tooltip>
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
  // 컨트롤 바가 hover 로만 나타나는 걸 처음 온 사람은 알 수 없다.
  // 입장 직후 몇 초간 바를 직접 보여주면서 안내 문구를 함께 띄운다.
  const [showHint, setShowHint] = useState(true);

  useEffect(() => {
    const timer = setTimeout(() => setShowHint(false), HINT_DURATION_MS);
    return () => clearTimeout(timer);
  }, []);

  return (
    <div
      className={`absolute inset-x-0 bottom-0 z-20 flex h-32 items-end justify-center pb-6 transition-opacity duration-300 hover:opacity-100 ${
        showHint ? 'opacity-100' : 'opacity-0'
      }`}
    >
      {/* 바와 별개 opacity — 래퍼만 쓰면 hover 마다 문구가 되살아난다.
          absolute — 레이아웃에 있으면 사라질 때 바가 밀려 내려간다. */}
      <p
        className={`text-text-secondary bg-bg-primary/90 shadow-card pointer-events-none absolute bottom-24 left-1/2 -translate-x-1/2 rounded-full px-3 py-1.5 text-xs whitespace-nowrap backdrop-blur-md transition-opacity duration-500 ${
          showHint ? 'opacity-100' : 'opacity-0'
        }`}
      >
        화면 아래쪽에 마우스를 올리면 마이크·카메라·나가기 버튼이 나타납니다
      </p>

      <div className="bg-bg-primary/90 border-border shadow-card pointer-events-auto flex items-center gap-3 rounded-full border px-6 py-3 backdrop-blur-md">
        {/* 마이크 */}
        <ControlButton
          tone={isMicOn ? 'active' : 'danger'}
          title={isMicOn ? '마이크 끄기' : '마이크 켜기'}
          onClick={onToggleMic}
        >
          {isMicOn ? <Mic size={20} /> : <MicOff size={20} />}
        </ControlButton>

        {/* 카메라 — off 를 마이크와 같은 danger 로 */}
        <ControlButton
          tone={isCamOn ? 'active' : 'danger'}
          title={isCamOn ? '카메라 끄기' : '카메라 켜기'}
          onClick={onToggleCamera}
        >
          {isCamOn ? <Video size={20} /> : <VideoOff size={20} />}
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
