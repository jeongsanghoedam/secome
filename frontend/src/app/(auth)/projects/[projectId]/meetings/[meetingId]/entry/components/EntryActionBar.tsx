'use client';

import { useQueryClient } from '@tanstack/react-query';
import { Camera, CameraOff, Mic, MicOff, Video, XCircle } from 'lucide-react';
import { useParams } from 'next/navigation';

import { Button, dialog, toast, Tooltip } from '@/components/common';
import { useCanJoin } from '@/hooks/useCanJoin';
import { useCancelMeeting, MEETINGS_QUERY_KEY, MeetingParticipant } from '@/hooks/useMeetings';
import { useCurrentMember } from '@/hooks/useMember';
import { ApiError } from '@/lib/api';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

interface EntryActionBarProps {
  startAt: string | undefined;
  participants: MeetingParticipant[];
  meetingStatus: string | undefined;
  onJoin: () => void;
}

export function EntryActionBar({
  startAt,
  participants,
  meetingStatus,
  onJoin,
}: EntryActionBarProps) {
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();
  const queryClient = useQueryClient();
  
  const { isMicOn, isCamOn, setMicOn, setCamOn } = useMeetingSettingsStore();
  const { canJoin } = useCanJoin(startAt);
  
  const { data: currentMember } = useCurrentMember();
  const cancelMeetingMutation = useCancelMeeting();

  // 현재 유저가 호스트인지 확인
  const isHost = currentMember 
    ? participants.find(p => p.memberId === currentMember.memberId)?.role === 'HOST'
    : false;
    
  const isCanceled = meetingStatus === 'CANCELED';

  const handleCancelMeeting = () => {
    dialog.open(
      <>
        <div className="p-6">
          <h2 className="text-text-primary mb-2 text-lg font-semibold">회의 취소</h2>
          <p className="text-text-secondary text-sm">
            정말로 이 회의를 취소하시겠습니까? <br />
            취소 후에는 다시 되돌릴 수 없습니다.
          </p>
        </div>
        <div className="bg-bg-secondary flex justify-end gap-2 p-4">
          <Button variant="secondary" onClick={() => dialog.close()}>
            돌아가기
          </Button>
          <Button
            variant="danger"
            isLoading={cancelMeetingMutation.isPending}
            onClick={() => {
              cancelMeetingMutation.mutate(meetingId, {
                onSuccess: () => {
                  toast.success('회의가 취소되었습니다.');
                  // 캐시 무효화로 화면 상태 즉시 업데이트
                  queryClient.invalidateQueries({ queryKey: ['meeting', meetingId] });
                  queryClient.invalidateQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
                  dialog.close();
                },
                onError: (error) => {
                  if (error instanceof ApiError) {
                    if (error.status === 409) {
                      toast.error('이미 종료 절차가 시작되었거나 종료/취소된 회의입니다.');
                    } else if (error.status === 403) {
                      toast.error('호스트만 회의를 취소할 수 있습니다.');
                    } else if (error.status === 412) {
                      toast.error('다른 요청과 충돌했습니다. 새로고침 후 다시 시도해주세요.');
                    } else {
                      toast.error('회의 취소에 실패했습니다.');
                    }
                  } else {
                    toast.error('회의 취소에 실패했습니다.');
                  }
                  dialog.close();
                },
              });
            }}
          >
            회의 취소
          </Button>
        </div>
      </>
    );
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
