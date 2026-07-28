'use client';

import { Camera, CameraOff, Clock, Mic, MicOff, Video } from 'lucide-react';

import { Button } from '@/components/common';
import { useCanJoin } from '@/hooks/useCanJoin';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

export function EntrySettingsPanel({
  startAt,
  onJoin,
}: {
  startAt: string | undefined;
  onJoin: () => void;
}) {
  const { isMicOn, isCamOn, setMicOn, setCamOn } = useMeetingSettingsStore();
  const { canJoin, minutesLeft } = useCanJoin(startAt);

  return (
    <div className="bg-bg-primary shadow-card rounded-lg p-4">
      <h2 className="text-text-primary mb-3 text-sm font-semibold">입장 전 설정</h2>

      <div className="flex flex-col gap-2">
        {/* 마이크 */}
        <button
          type="button"
          onClick={() => setMicOn(!isMicOn)}
          className={`flex items-center justify-between rounded-lg px-3 py-2.5 transition-colors ${
            isMicOn ? 'bg-bg-secondary' : 'bg-error/10'
          }`}
        >
          <span className="text-text-primary flex items-center gap-2 text-sm">
            {isMicOn ? (
              <Mic size={15} className="text-success" />
            ) : (
              <MicOff size={15} className="text-error" />
            )}
            마이크
          </span>
          <span className={`text-xs font-medium ${isMicOn ? 'text-success' : 'text-error'}`}>
            {isMicOn ? 'ON' : 'OFF'}
          </span>
        </button>

        {/* 카메라 */}
        <button
          type="button"
          onClick={() => setCamOn(!isCamOn)}
          className={`flex items-center justify-between rounded-lg px-3 py-2.5 transition-colors ${
            isCamOn ? 'bg-bg-secondary' : 'bg-error/10'
          }`}
        >
          <span className="text-text-primary flex items-center gap-2 text-sm">
            {isCamOn ? (
              <Camera size={15} className="text-success" />
            ) : (
              <CameraOff size={15} className="text-text-muted" />
            )}
            카메라
          </span>
          <span className={`text-xs font-medium ${isCamOn ? 'text-success' : 'text-text-muted'}`}>
            {isCamOn ? 'ON' : 'OFF'}
          </span>
        </button>
      </div>

      {/* 입장 버튼 영역 */}
      <div className="mt-4">
        {!canJoin && minutesLeft > 5 && (
          <div className="bg-warning/10 text-warning mb-3 rounded-lg px-3 py-2 text-xs">
            <Clock size={12} className="mr-1 inline" />
            회의 시작 {minutesLeft}분 전입니다. 시작 5분 전부터 입장할 수 있습니다.
          </div>
        )}

        <Button
          onClick={onJoin}
          disabled={!canJoin}
          className="flex w-full items-center justify-center gap-2"
        >
          <Video size={15} />
          회의 입장하기
        </Button>
      </div>
    </div>
  );
}
