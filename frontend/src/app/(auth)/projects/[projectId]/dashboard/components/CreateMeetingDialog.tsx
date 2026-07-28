'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { X } from 'lucide-react';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { MEETINGS_QUERY_KEY } from '@/hooks/useMeetings';
import { api } from '@/lib/api';

export function CreateMeetingDialog({
  projectId,
  onSuccess,
}: {
  projectId: string;
  onSuccess: () => void;
}) {
  const queryClient = useQueryClient();
  const [title, setTitle] = useState('');
  const [startAt, setStartAt] = useState(''); // datetime-local 원본값 유지
  const [participantIds, setParticipantIds] = useState<number[]>([]);
  const [idInput, setIdInput] = useState('');

  const { mutate: createMeeting, isPending: loading } = useMutation({
    mutationFn: (data: {
      projectId: number;
      title: string;
      startAt: string;
      participantMemberIds: number[];
    }) => api.post('/api/meetings', data),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
      toast.success('회의가 생성되었습니다.');
      onSuccess();
      dialog.close();
    },
    onError: () => {
      toast.error('회의 생성에 실패했습니다.');
    },
  });

  const addParticipant = () => {
    const id = Number(idInput.trim());
    if (!idInput.trim() || isNaN(id) || id <= 0) {
      toast.error('유효한 회원 ID를 입력해주세요.');
      return;
    }
    if (participantIds.includes(id)) {
      toast.error('이미 추가된 ID입니다.');
      return;
    }
    setParticipantIds((prev) => [...prev, id]);
    setIdInput('');
  };

  const removeParticipant = (id: number) => {
    setParticipantIds((prev) => prev.filter((p) => p !== id));
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter') {
      e.preventDefault();
      addParticipant();
    }
  };

  const handleCreate = (e: React.FormEvent) => {
    e.preventDefault();
    if (participantIds.length === 0) {
      toast.error('참가자를 최소 1명 이상 추가해주세요.');
      return;
    }
    // submit 시점에 ISO 변환
    const isoStartAt = new Date(startAt).toISOString();
    createMeeting({
      projectId: Number(projectId),
      title,
      startAt: isoStartAt,
      participantMemberIds: participantIds,
    });
  };

  return (
    <Dialog>
      <Dialog.Header>새 회의 생성</Dialog.Header>
      <Dialog.Body>
        <form id="create-meeting-form" onSubmit={handleCreate} className="flex flex-col gap-4">
          {/* 회의 제목 */}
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

          {/* 시작 일시 */}
          <div className="flex flex-col gap-1.5">
            <label className="text-sm font-medium text-text-primary">시작 일시</label>
            <input
              required
              type="datetime-local"
              value={startAt}
              onChange={(e) => setStartAt(e.target.value)}
              className="border-border text-text-primary focus:border-text-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
            />
          </div>

          {/* 참가자 ID 입력 */}
          <div className="flex flex-col gap-1.5">
            <label className="text-sm font-medium text-text-primary">
              참가자 추가
              <span className="ml-1 font-normal text-text-secondary">(회원 ID 입력)</span>
            </label>
            <div className="flex gap-2">
              <input
                type="number"
                min={1}
                placeholder="회원 ID"
                value={idInput}
                onChange={(e) => setIdInput(e.target.value)}
                onKeyDown={handleKeyDown}
                className="border-border text-text-primary placeholder:text-text-muted focus:border-text-primary min-w-0 flex-1 rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
              <Button type="button" variant="secondary" size="sm" onClick={addParticipant}>
                추가
              </Button>
            </div>

            {/* 추가된 참가자 태그 목록 */}
            {participantIds.length > 0 && (
              <div className="mt-1 flex flex-wrap gap-1.5">
                {participantIds.map((id) => (
                  <span
                    key={id}
                    className="bg-bg-secondary text-text-primary flex items-center gap-1 rounded-full px-2.5 py-1 text-xs"
                  >
                    ID: {id}
                    <button
                      type="button"
                      onClick={() => removeParticipant(id)}
                      className="text-text-muted hover:text-text-primary ml-0.5 transition-colors"
                    >
                      <X size={12} />
                    </button>
                  </span>
                ))}
              </div>
            )}

            {participantIds.length === 0 && (
              <p className="text-xs text-text-muted">참가자를 최소 1명 이상 추가해야 합니다.</p>
            )}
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
