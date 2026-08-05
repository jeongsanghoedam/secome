'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { MEETINGS_QUERY_KEY } from '@/hooks/useMeetings';
import { useProjectMembers } from '@/hooks/useProjectMembers';
import { api } from '@/lib/api';

export function CreateMeetingDialog({
  projectId,
  onSuccess,
}: {
  projectId: string;
  /** 생성 후 호출부가 따로 할 일이 있을 때만. 캐시 무효화·엔트리 이동은 이 안에서 한다. */
  onSuccess?: () => void;
}) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [title, setTitle] = useState('');
  const [startAt, setStartAt] = useState(''); // datetime-local 원본값 유지
  const [participantIds, setParticipantIds] = useState<number[]>([]);

  const { data: members = [] } = useProjectMembers(projectId);

  const { mutate: createMeeting, isPending: loading } = useMutation({
    mutationFn: (data: {
      projectId: number;
      title: string;
      startAt: string;
      participantMemberIds: number[];
    }) => api.post<{ id: number }>('/api/meetings', data),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
      toast.success('회의가 생성되었습니다.');
      onSuccess?.();
      dialog.close();
      // 만들자마자 세션·참고 문서를 준비하러 간다 — 방금 만든 회의의 엔트리 페이지로
      router.push(`/projects/${projectId}/meetings/${created.id}/entry`);
    },
    onError: () => {
      toast.error('회의 생성에 실패했습니다.');
    },
  });

  const toggleParticipant = (memberId: number) => {
    setParticipantIds((prev) =>
      prev.includes(memberId) ? prev.filter((id) => id !== memberId) : [...prev, memberId],
    );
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
            <label className="text-text-primary text-sm font-medium">회의 제목</label>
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
            <label className="text-text-primary text-sm font-medium">시작 일시</label>
            <input
              required
              type="datetime-local"
              value={startAt}
              onChange={(e) => setStartAt(e.target.value)}
              className="border-border text-text-primary focus:border-text-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
            />
          </div>

          {/* 참가자 선택 */}
          <div className="flex flex-col gap-1.5">
            <label className="text-text-primary text-sm font-medium">참가자 선택</label>
            <div className="border-border flex max-h-48 flex-col gap-1 overflow-y-auto rounded-md border p-2">
              {members.length === 0 ? (
                <p className="text-text-muted p-2 text-xs">조회된 멤버가 없습니다.</p>
              ) : (
                members.map((member) => (
                  <label
                    key={member.memberId}
                    className="hover:bg-bg-hover flex cursor-pointer items-center gap-3 rounded-md p-2"
                  >
                    <input
                      type="checkbox"
                      checked={participantIds.includes(member.memberId)}
                      onChange={() => toggleParticipant(member.memberId)}
                      className="border-border text-text-primary focus:ring-text-primary h-4 w-4 rounded"
                    />
                    {member.profileImageUrl ? (
                      <img
                        src={member.profileImageUrl}
                        alt="profile"
                        className="h-6 w-6 rounded-full object-cover"
                      />
                    ) : (
                      <div className="bg-bg-tertiary h-6 w-6 rounded-full" />
                    )}
                    <span className="text-text-primary flex items-center gap-1 text-sm">
                      {member.name || member.email || '이름 없음'}
                      {member.role === 'LEADER' && (
                        <span title="프로젝트 리더" className="text-warning ml-1">
                          👑
                        </span>
                      )}
                    </span>
                    <span className="text-text-muted ml-auto text-xs">{member.email}</span>
                  </label>
                ))
              )}
            </div>

            {participantIds.length === 0 && (
              <p className="text-text-muted text-xs">참가자를 최소 1명 이상 추가해야 합니다.</p>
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
