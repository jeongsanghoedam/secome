'use client';

import { useRouter } from 'next/navigation';

import { Button, Dialog, dialog } from '@/components/common';
import { useCancelMeeting } from '@/hooks/useMeetings';

/**
 * 회의 취소 확인 다이얼로그. 캐시 무효화·토스트는 useCancelMeeting 이 맡는다.
 *
 * 뮤테이션을 **이 컴포넌트 안에서** 들고 있어야 한다. dialog.open() 은 넘겨받은 엘리먼트를
 * 스토어에 그대로 보관하므로(Dialog.tsx 참고), 여는 쪽에서 isPending 을 props 로 내리면
 * 열린 순간의 false 가 박제돼서 로딩 표시도, 중복 요청 차단도 동작하지 않는다.
 */
export function CancelMeetingDialog({
  projectId,
  meetingId,
}: {
  projectId: string;
  meetingId: string;
}) {
  const router = useRouter();
  const cancelMeeting = useCancelMeeting(projectId);

  const handleCancel = () => {
    cancelMeeting.mutate(meetingId, {
      onSuccess: () => {
        // 취소된 회의의 입장 페이지에 남을 이유가 없다 — 대시보드로 보낸다.
        // replace: 뒤로가기로 취소된 회의의 입장 페이지에 돌아오지 않게 한다.
        // 이동하면 화면의 '취소됨' 배지를 볼 기회가 없어, 훅이 띄우는 토스트가 유일한 피드백이다.
        router.replace(`/projects/${projectId}/dashboard`);
      },
      onSettled: () => dialog.close(),
    });
  };

  return (
    <Dialog>
      <Dialog.Header>회의 취소</Dialog.Header>
      <Dialog.Body>
        <p className="text-text-secondary text-sm">
          정말로 이 회의를 취소하시겠습니까? <br />
          취소 후에는 다시 되돌릴 수 없습니다.
        </p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="secondary" onClick={() => dialog.close()}>
          돌아가기
        </Button>
        <Button variant="danger" isLoading={cancelMeeting.isPending} onClick={handleCancel}>
          회의 취소
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
