'use client';

import { Plus } from 'lucide-react';
import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';

import { Button, toast } from '@/components/common';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';
import { ApiError } from '@/lib/api';

import { SessionEditorItem, SessionItem } from './SessionEditorItem';

export function SessionPlanPanel({
  meetingId,
  readOnly = false,
}: {
  meetingId: string;
  /** 진행 중인 회의 등 세션을 고치면 안 되는 상태. 편집 버튼을 숨긴다 */
  readOnly?: boolean;
}) {
  const { data: sessionsData, saveSessions, isSaving } = useMeetingSessions(meetingId);

  const [editingSessions, setEditingSessions] = useState<SessionItem[]>([]);
  const [isEditing, setIsEditing] = useState(false);

  // 편집 도중 회의가 시작되면 편집을 닫는다 — isEditing 이 풀리면서
  // 아래 useEffect 가 작성 중이던 내용을 서버 데이터로 되돌린다.
  useEffect(() => {
    if (readOnly) setIsEditing(false);
  }, [readOnly]);

  useEffect(() => {
    // 편집 중에는 refetch(예: 다른 사람이 저장)가 작성 중인 내용을 덮어쓰지 않게 한다.
    // 편집 종료(취소/저장) 시 isEditing이 false가 되면서 서버 데이터로 다시 동기화된다.
    if (isEditing || !sessionsData?.sessions) return;
    setEditingSessions(
      sessionsData.sessions.map((s) => ({
        topic: s.topic,
        durationMinutes: s.durationMinutes,
        goals: s.goals,
      })),
    );
  }, [sessionsData, isEditing]);

  const handleSaveSessions = () => {
    if (editingSessions.some((s) => !s.topic.trim())) {
      toast.error('세션 주제를 모두 입력해주세요.');
      return;
    }
    if (editingSessions.some((s) => s.goals.length === 0)) {
      toast.error('각 세션에 목표를 최소 1개 이상 입력해주세요.');
      return;
    }
    saveSessions(
      { sessions: editingSessions },
      {
        onSuccess: () => {
          toast.success('세션이 저장되었습니다.');
          setIsEditing(false);
        },
        onError: (err) => {
          if (err instanceof ApiError && err.status === 403) {
            toast.error('호스트만 세션을 수정할 수 있습니다.');
          } else {
            toast.error('세션 저장에 실패했습니다.');
          }
        },
      },
    );
  };

  const addSession = () => {
    setEditingSessions((prev) => [...prev, { topic: '', durationMinutes: 10, goals: [] }]);
  };

  // 렌더 중에 찾으면 안 된다 — 페이지 전체가 한 번에 마운트되는 경로(클라이언트 사이드
  // 네비게이션)에서는 이 컴포넌트가 렌더될 때 부모의 포털 컨테이너가 아직 커밋 전이라
  // null 이 잡히고, 그러면 편집·저장 버튼이 통째로 사라진다.
  const [portalTarget, setPortalTarget] = useState<HTMLElement | null>(null);
  useEffect(() => {
    setPortalTarget(document.getElementById('session-action-portal'));
  }, []);

  return (
    <div className="flex flex-col h-full flex-1 relative">
      {portalTarget && createPortal(
        <div className="flex items-center gap-3">
          {sessionsData && (
            <span className="text-text-muted text-xs font-normal mt-1">
              총 {sessionsData.sessions.reduce((s, t) => s + t.durationMinutes, 0)}분
            </span>
          )}
          {!readOnly && (
            <div className="flex gap-2">
              {isEditing ? (
                <>
                  {/* isEditing이 풀리면 위 useEffect가 서버 데이터로 되돌린다 */}
                  <Button variant="secondary" size="sm" onClick={() => setIsEditing(false)}>
                    취소
                  </Button>
                  <Button size="sm" onClick={handleSaveSessions} isLoading={isSaving}>
                    저장
                  </Button>
                </>
              ) : (
                <Button variant="secondary" size="sm" onClick={() => setIsEditing(true)}>
                  편집
                </Button>
              )}
            </div>
          )}
        </div>,
        portalTarget
      )}

      {editingSessions.length === 0 ? (
        <div className="py-8 text-center">
          <p className="text-text-muted text-sm">등록된 세션이 없습니다.</p>
          {isEditing && (
            <Button variant="secondary" size="sm" className="mt-3" onClick={addSession}>
              <Plus size={14} className="mr-1" /> 첫 세션 추가
            </Button>
          )}
        </div>
      ) : (
        <div className="flex flex-col gap-3">
          {editingSessions.map((session, idx) => (
            <SessionEditorItem
              key={idx}
              session={session}
              index={idx}
              editable={isEditing}
              onChange={(updated) =>
                setEditingSessions((prev) => prev.map((s, i) => (i === idx ? updated : s)))
              }
              onRemove={() => setEditingSessions((prev) => prev.filter((_, i) => i !== idx))}
            />
          ))}

          {isEditing && (
            <button
              type="button"
              onClick={addSession}
              className="border-border text-text-secondary hover:bg-msg-hover flex w-full items-center justify-center gap-2 rounded-lg border border-dashed py-3 text-sm transition-colors"
            >
              <Plus size={14} /> 세션 추가
            </button>
          )}
        </div>
      )}
    </div>
  );
}
