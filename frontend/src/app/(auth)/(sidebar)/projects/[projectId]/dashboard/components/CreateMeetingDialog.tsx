'use client';

import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { api } from '@/lib/api';

export function CreateMeetingDialog({ projectId, onSuccess }: { projectId: string; onSuccess: () => void }) {
  const [title, setTitle] = useState('');
  const [startAt, setStartAt] = useState('');

  const { mutate: createMeeting, isPending: loading } = useMutation({
    mutationFn: (data: { projectId: number; title: string; startAt: string; sessions: any[] }) =>
      api.post('/api/meetings', data),
    onSuccess: () => {
      toast.success('회의가 생성되었습니다.');
      onSuccess();
      dialog.close();
    },
    onError: () => {
      toast.error('회의 생성에 실패했습니다.');
    },
  });

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    createMeeting({ projectId: Number(projectId), title, startAt, sessions: [] });
  };

  return (
    <Dialog>
      <Dialog.Header>새 회의 생성</Dialog.Header>
      <Dialog.Body>
        <form id="create-meeting-form" onSubmit={handleCreate} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <label className="text-sm font-medium text-text-primary">회의 제목</label>
            <input
              required
              placeholder="회의 제목을 입력하세요"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="border-border text-text-primary placeholder:text-text-muted focus:border-text-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
            />
          </div>
          <div className="flex flex-col gap-1.5">
            <label className="text-sm font-medium text-text-primary">시작 일시</label>
            <input
              required
              type="datetime-local"
              value={startAt}
              onChange={(e) => setStartAt(new Date(e.target.value).toISOString())}
              className="border-border text-text-primary focus:border-text-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
            />
          </div>
        </form>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button type="submit" form="create-meeting-form" isLoading={loading}>
          만들기
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
