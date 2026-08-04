'use client';

import { Button, Dialog, dialog } from '@/components/common';

/** 저장하지 않은 작성 내용을 두고 나갈 때의 확인. 초안 보관이 없으므로 나가면 그대로 사라진다. */
export function LeaveWriteDialog({ onLeave }: { onLeave: () => void }) {
  return (
    <Dialog>
      <Dialog.Header>저장하지 않고 나갈까요?</Dialog.Header>
      <Dialog.Body>
        <p className="text-text-secondary text-sm">
          작성 중인 내용은 저장되지 않았습니다. 지금 나가면 되돌릴 수 없습니다.
        </p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          계속 작성
        </Button>
        <Button
          variant="danger"
          onClick={() => {
            dialog.close();
            onLeave();
          }}
        >
          나가기
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
