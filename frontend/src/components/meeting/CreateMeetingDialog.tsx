'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { MEETINGS_QUERY_KEY } from '@/hooks/useMeetings';
import { useNow } from '@/hooks/useNow';
import { useProjectMembers } from '@/hooks/useProjectMembers';
import { api } from '@/lib/api';
import {
  earliestStart,
  JOIN_WINDOW_MS,
  startInputToMs,
  toStartInput,
  type StartInput,
} from '@/lib/meetingSchedule';

/** 빠른 선택 — 대부분의 회의는 "지금 곧" 또는 "내일 오전"이다. 달력을 열 일을 줄인다. */
const PRESETS = [
  { label: '5분 뒤', at: (now: number) => earliestStart(now) },
  { label: '30분 뒤', at: (now: number) => new Date(now + 30 * 60_000) },
  { label: '1시간 뒤', at: (now: number) => new Date(now + 60 * 60_000) },
  {
    label: '내일 10시',
    at: (now: number) => {
      const at = new Date(now);
      at.setDate(at.getDate() + 1);
      at.setHours(10, 0, 0, 0);
      return at;
    },
  },
];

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
  // datetime-local 하나 대신 date + time 두 입력을 쓴다. 네이티브 datetime-local 은 값을
  // 고른 뒤에도 팝업이 남아 바깥을 눌러야 닫혔다 — date 는 날짜를 고르는 순간 닫히고,
  // time 은 팝업 없이 자리에서 입력된다.
  const [start, setStart] = useState<StartInput>(() => toStartInput(earliestStart(Date.now())));
  const [participantIds, setParticipantIds] = useState<number[]>([]);
  // 하한 안내가 시간이 흐르면서 켜지고 꺼진다(고른 시각이 지금에 가까워질 수 있다)
  const now = useNow(10_000);

  const startMs = startInputToMs(start);
  const earliest = earliestStart(now);
  /** 만든 즉시 입장 상태가 되는 회의는 준비할 시간이 없다 — 5분 하한을 둔다 */
  const tooSoon = Number.isFinite(startMs) && startMs - now < JOIN_WINDOW_MS;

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
    if (!Number.isFinite(startMs)) {
      toast.error('시작 일시를 입력해주세요.');
      return;
    }
    if (tooSoon) {
      // 기본값을 그대로 두고 오래 머문 경우도 여기로 온다 — 눌러도 조용히 실패하지 않게 알린다
      toast.error('시작 시간은 지금부터 5분 뒤 이후여야 합니다.');
      return;
    }
    createMeeting({
      projectId: Number(projectId),
      title,
      startAt: new Date(startMs).toISOString(),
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

          {/* 시작 일시 — 날짜·시간을 따로 받는다(위 상태 주석 참고) */}
          <div className="flex flex-col gap-1.5">
            <label className="text-text-primary text-sm font-medium">시작 일시</label>
            <div className="flex gap-2">
              <input
                required
                type="date"
                value={start.date}
                min={toStartInput(new Date(now)).date}
                onChange={(e) => setStart((prev) => ({ ...prev, date: e.target.value }))}
                className="border-border text-text-primary focus:border-text-primary flex-1 rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
              <input
                required
                type="time"
                value={start.time}
                onChange={(e) => setStart((prev) => ({ ...prev, time: e.target.value }))}
                className="border-border text-text-primary focus:border-text-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
            </div>
            <div className="flex flex-wrap gap-1.5">
              {PRESETS.map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => setStart(toStartInput(preset.at(Date.now())))}
                  className="border-border text-text-secondary hover:bg-bg-hover hover:text-text-primary rounded-full border px-2.5 py-1 text-xs transition-colors"
                >
                  {preset.label}
                </button>
              ))}
            </div>
            {tooSoon ? (
              <p className="text-error text-xs">
                시작 시간은 지금부터 5분 뒤 이후여야 합니다 (가장 이른 시각{' '}
                {toStartInput(earliest).time}).
              </p>
            ) : (
              <p className="text-text-muted text-xs">시작 5분 전부터 입장할 수 있습니다.</p>
            )}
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
