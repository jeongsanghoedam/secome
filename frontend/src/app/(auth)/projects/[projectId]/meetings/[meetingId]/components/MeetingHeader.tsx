'use client';

import { PhoneForwarded } from 'lucide-react';

import { Button, Dialog, dialog } from '@/components/common';

export function MeetingHeader({
  title,
  isHost,
  onEndMeeting,
}: {
  title: string | undefined;
  isHost: boolean;
  onEndMeeting: () => void;
}) {
  const confirmEndMeeting = () => {
    dialog.open(
      <Dialog>
        <Dialog.Header>회의 종료</Dialog.Header>
        <Dialog.Body>정말 회의를 종료하시겠습니까? 참여 중인 모든 인원이 퇴장됩니다.</Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={() => dialog.close()}>
            취소
          </Button>
          <Button
            variant="danger"
            onClick={() => {
              dialog.close();
              onEndMeeting();
            }}
          >
            종료하기
          </Button>
        </Dialog.Footer>
      </Dialog>,
    );
  };

  return (
    <div className="bg-bg-primary border-border z-20 flex h-16 shrink-0 items-center justify-between border-b px-6">
      {/* 왼쪽: 회의 제목 */}
      {/* TODO: 세션 진행 상태(현재 세션 주제·남은 시간·다음 세션 전환)는
          서버가 현재 세션을 내려주는 API가 생기면 여기에 붙인다. */}
      <span className="text-text-primary text-sm font-semibold">{title ?? '회의'}</span>

      {/* 오른쪽: 회의 종료 버튼 */}
      <div className="flex items-center gap-3">
        {isHost && (
          <Button variant="danger" size="sm" onClick={confirmEndMeeting} className="gap-1.5">
            <PhoneForwarded size={14} />
            회의 종료
          </Button>
        )}
      </div>
    </div>
  );
}
