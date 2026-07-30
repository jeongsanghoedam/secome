'use client';

import { Camera, CameraOff, Mic, MicOff, Video, XCircle } from 'lucide-react';
import { useParams } from 'next/navigation';

import { Button, dialog, Tooltip } from '@/components/common';
import { MeetingParticipant, MeetingStatus } from '@/hooks/useMeetings';
import { useCurrentMember } from '@/hooks/useMember';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

import { CancelMeetingDialog } from './CancelMeetingDialog';

interface EntryActionBarProps {
  // 입장 가능 여부는 페이지가 계산해서 내려준다 — 여기서 useCanJoin 을 또 부르면
  // 10초짜리 타이머가 둘로 갈라져 배너와 버튼의 판단이 잠깐 어긋난다.
  canJoin: boolean;
  participants: MeetingParticipant[];
  meetingStatus: MeetingStatus | undefined;
  onJoin: () => void;
}

export function EntryActionBar({
  canJoin,
  participants,
  meetingStatus,
  onJoin,
}: EntryActionBarProps) {
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  const { isMicOn, isCamOn, setMicOn, setCamOn } = useMeetingSettingsStore();

  const { data: currentMember } = useCurrentMember();

  // 현재 유저가 호스트인지 확인
  const isHost = currentMember 
    ? participants.find(p => p.memberId === currentMember.memberId)?.role === 'HOST'
    : false;
    
  const isCanceled = meetingStatus === 'CANCELED';

  const handleCancelMeeting = () => {
    dialog.open(<CancelMeetingDialog projectId={projectId} meetingId={meetingId} />);
  };

  return (
    <div className="bg-bg-secondary/20 border-t border-border p-4 rounded-b-xl">
      <div className="flex flex-col lg:flex-row items-center justify-between gap-4">
        
        {/* 좌측: 마이크 / 카메라 설정 */}
        <div className="flex w-full lg:w-auto items-center gap-3">
          <Tooltip content={isMicOn ? '현재 마이크 켜짐 - 클릭하여 끄기' : '현재 마이크 꺼짐 - 클릭하여 켜기'}>
            <button
              type="button"
              onClick={() => setMicOn(!isMicOn)}
              className={`flex items-center gap-2 rounded-full px-4 py-2 text-sm font-medium transition-colors ${
                isMicOn ? 'bg-bg-secondary text-success hover:bg-bg-hover' : 'bg-error/10 text-error hover:bg-error/20'
              }`}
            >
              {isMicOn ? <Mic size={16} /> : <MicOff size={16} />}
              마이크
            </button>
          </Tooltip>
          
          <Tooltip content={isCamOn ? '현재 비디오 켜짐 - 클릭하여 끄기' : '현재 비디오 꺼짐 - 클릭하여 켜기'}>
            <button
              type="button"
              onClick={() => setCamOn(!isCamOn)}
              className={`flex items-center gap-2 rounded-full px-4 py-2 text-sm font-medium transition-colors ${
                isCamOn ? 'bg-bg-secondary text-success hover:bg-bg-hover' : 'bg-error/10 text-error hover:bg-error/20'
              }`}
            >
              {isCamOn ? <Camera size={16} /> : <CameraOff size={16} />}
              비디오
            </button>
          </Tooltip>
        </div>

        {/* 우측: 취소 및 시작 버튼 */}
        <div className="flex w-full lg:w-auto items-center gap-3">
          {isHost && !isCanceled && (
            <Button
              variant="secondary"
              onClick={handleCancelMeeting}
              className="flex-1 lg:flex-none flex items-center justify-center gap-2 text-error hover:bg-error/10"
            >
              <XCircle size={15} />
              회의 취소
            </Button>
          )}

          <Button
            onClick={onJoin}
            disabled={!canJoin || isCanceled}
            className="flex-1 lg:flex-none flex items-center justify-center gap-2 px-8"
          >
            <Video size={15} />
            {isCanceled ? '취소된 회의' : '회의 입장하기'}
          </Button>
        </div>
        
      </div>
    </div>
  );
}
