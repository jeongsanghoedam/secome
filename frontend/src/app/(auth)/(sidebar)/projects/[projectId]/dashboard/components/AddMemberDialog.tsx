'use client';

import { useMutation } from '@tanstack/react-query';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { api } from '@/lib/api';

export function AddMemberDialog({ projectId }: { projectId: string }) {
  const [memberId, setMemberId] = useState('');

  const { mutate: addMember, isPending: loading } = useMutation({
    mutationFn: (id: number) => api.post(`/api/projects/${projectId}/members`, { memberId: id }),
    onSuccess: () => {
      toast.success('멤버가 추가되었습니다.');
      dialog.close();
    },
    onError: () => {
      toast.error('멤버 추가에 실패했습니다.');
    },
  });

  const handleAddMember = (e: React.FormEvent) => {
    e.preventDefault();
    addMember(Number(memberId));
  };

  return (
    <Dialog>
      <Dialog.Header>멤버 추가</Dialog.Header>
      <Dialog.Body>
        <form id="add-member-form" onSubmit={handleAddMember} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <label className="text-text-primary text-sm font-medium">멤버 ID</label>
            <input
              required
              type="number"
              placeholder="멤버 ID 입력"
              value={memberId}
              onChange={(e) => setMemberId(e.target.value)}
              className="border-border text-text-primary placeholder:text-text-muted focus:border-text-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
            />
          </div>
        </form>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button type="submit" form="add-member-form" isLoading={loading}>
          추가하기
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
