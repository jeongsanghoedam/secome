'use client';

import { Plus } from 'lucide-react';
import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';

import { Button, Loader, toast } from '@/components/common';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';

import { SessionEditorItem, SessionItem } from './SessionEditorItem';

/** 서버 세션을 로컬 초안 형태로 — id·status 등 서버 전용 필드를 뺀 비교 가능한 모양 */
function toDraft(sessions: { topic: string; durationMinutes: number; goals: string[] }[]): SessionItem[] {
  return sessions.map((s) => ({ topic: s.topic, durationMinutes: s.durationMinutes, goals: s.goals }));
}

export function SessionPlanPanel({
  meetingId,
  projectId,
  readOnly = false,
}: {
  meetingId: string;
  projectId: string;
  /** 진행 중인 회의 등 세션을 고치면 안 되는 상태. 저장·추가를 막고 읽기 전용으로 보여준다 */
  readOnly?: boolean;
}) {
  const { data: sessionsData, saveSessions, isSaving } = useMeetingSessions(meetingId, projectId);

  // 편집 모드 토글이 없다 — 세션은 항상 바로 고칠 수 있고(readOnly 가 아니라면),
  // 이 초안이 서버 저장분과 달라졌는지만으로 저장 버튼 노출을 판단한다.
  //
  // null = "서버에서 아직 한 번도 안 받아옴". 초기값을 []로 두면, 데이터가 막 도착한
  // 첫 렌더에 editingSessions([])와 sessionsData(실제 세션들)가 서로 달라 isDirty가
  // true로 잘못 계산되고, 그러면 아래 sync effect가 "사용자가 편집 중"이라고 착각해
  // 영원히 동기화를 건너뛴다 — 세션이 있어도 화면엔 계속 빈 목록만 보이는 버그였다.
  // null 로 "아직 초기화 안 됨"을 별도로 표시해야 이 오탐을 피할 수 있다.
  const [editingSessions, setEditingSessions] = useState<SessionItem[] | null>(null);
  const isDirty =
    editingSessions !== null &&
    JSON.stringify(editingSessions) !== JSON.stringify(toDraft(sessionsData?.sessions ?? []));

  useEffect(() => {
    // 되돌릴 수 없는 로컬 변경분(dirty)은 refetch(예: 다른 사람의 저장)가 덮어쓰지 않는다.
    // 다만 회의가 시작돼 readOnly 가 되면 어차피 저장할 수 없으므로, 그 순간엔 로컬 초안이
    // 아니라 서버에 실제로 저장된 값을 보여줘야 한다 — dirty 여도 강제로 동기화한다.
    if ((isDirty && !readOnly) || !sessionsData?.sessions) return;
    setEditingSessions(toDraft(sessionsData.sessions));
    // eslint-disable-next-line react-hooks/exhaustive-deps -- isDirty 는 sessionsData 에서 파생된 값, deps 에 넣으면 매 렌더 재계산과 얽힌다
  }, [sessionsData, readOnly]);

  const handleSaveSessions = () => {
    // 목표 입력칸은 항상 최소 1개가 열려 있어 빈 칸으로 남을 수 있다 — 저장 시점에
    // 정리한다. 로컬 상태도 같이 정리해야 refetch 후 서버 값과 비교하는 isDirty 가
    // 저절로 꺼진다(안 그러면 지워진 빈 칸이 로컬에만 남아 저장 버튼이 계속 떠 있다).
    const cleaned = (editingSessions ?? []).map((s) => ({
      ...s,
      goals: s.goals.map((g) => g.trim()).filter(Boolean),
    }));
    if (cleaned.some((s) => !s.topic.trim())) {
      toast.error('세션 주제를 모두 입력해주세요.');
      return;
    }
    if (cleaned.some((s) => s.goals.length === 0)) {
      toast.error('각 세션에 목표를 최소 1개 이상 입력해주세요.');
      return;
    }
    setEditingSessions(cleaned);
    // 실패 안내는 훅이 맡는다 — 여기서 또 띄우면 토스트가 두 개 뜬다.
    saveSessions(
      { sessions: cleaned },
      { onSuccess: () => toast.success('세션이 저장되었습니다.') },
    );
  };

  const addSession = () => {
    setEditingSessions((prev) => [...(prev ?? []), { topic: '', durationMinutes: 10, goals: [''] }]);
  };

  // ── 드래그로 순서 바꾸기 — SessionEditorItem 의 좌측 핸들에서만 시작된다.
  // draggable 이 그 핸들 하나뿐이라(카드 전체가 아니라) 여기서 시작 지점을 따로
  // 걸러낼 필요가 없다 — 브라우저가 애초에 핸들 밖에서는 드래그를 만들지 않는다.
  const [dragIndex, setDragIndex] = useState<number | null>(null);
  const [overIndex, setOverIndex] = useState<number | null>(null);

  const handleDragStart = (index: number) => (e: React.DragEvent) => {
    setDragIndex(index);
    e.dataTransfer.effectAllowed = 'move';
    // Firefox 는 dragstart 에서 setData 를 안 부르면 드래그 자체가 시작되지 않는다
    e.dataTransfer.setData('text/plain', '');
  };

  const handleDragOver = (index: number) => (e: React.DragEvent<HTMLDivElement>) => {
    if (dragIndex === null) return;
    e.preventDefault();
    e.dataTransfer.dropEffect = 'move';
    if (overIndex !== index) setOverIndex(index);
  };

  const handleDrop = (index: number) => (e: React.DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    if (dragIndex !== null && dragIndex !== index) {
      setEditingSessions((prev) => {
        const next = [...(prev ?? [])];
        const [moved] = next.splice(dragIndex, 1);
        next.splice(index, 0, moved);
        return next;
      });
    }
    setDragIndex(null);
    setOverIndex(null);
  };

  const handleDragEnd = () => {
    setDragIndex(null);
    setOverIndex(null);
  };

  // 렌더 중에 찾으면 안 된다 — 페이지 전체가 한 번에 마운트되는 경로(클라이언트 사이드
  // 네비게이션)에서는 이 컴포넌트가 렌더될 때 부모의 포털 컨테이너가 아직 커밋 전이라
  // null 이 잡히고, 그러면 편집·저장 버튼이 통째로 사라진다.
  const [portalTarget, setPortalTarget] = useState<HTMLElement | null>(null);
  useEffect(() => {
    setPortalTarget(document.getElementById('session-action-portal'));
  }, []);

  // 아직 서버에서 한 번도 못 받아온 상태 — "세션 없음"으로 위장하지 않고 로딩으로 보여준다
  if (editingSessions === null) {
    return (
      <div className="flex justify-center py-8">
        <Loader label="세션을 불러오는 중..." />
      </div>
    );
  }

  return (
    <div className="relative flex h-full flex-1 flex-col">
      {portalTarget &&
        createPortal(
          <div className="flex items-center gap-3">
            <span className="text-text-muted mt-1 text-xs font-normal">
              총 {editingSessions.reduce((sum, s) => sum + s.durationMinutes, 0)}분
            </span>
            {/* 변경 사항이 있을 때만, 편집 버튼이 있던 그 자리에 저장 버튼이 대신 뜬다 */}
            {!readOnly && isDirty && (
              <Button size="sm" onClick={handleSaveSessions} isLoading={isSaving}>
                저장하기
              </Button>
            )}
          </div>,
          portalTarget,
        )}

      {editingSessions.length === 0 ? (
        <div className="py-8 text-center">
          <p className="text-text-muted text-sm">등록된 세션이 없습니다.</p>
          {!readOnly && (
            <Button variant="secondary" size="sm" className="mt-3" onClick={addSession}>
              <Plus size={14} className="mr-1" /> 첫 세션 추가
            </Button>
          )}
        </div>
      ) : (
        // 회의록 목록과 같은 플랫 목록 — 행 사이 여백 없이 각 행의 border-b 하나로만 나뉜다
        <div className="flex flex-col">
          {editingSessions.map((session, idx) => (
            <div
              key={idx}
              onDragOver={handleDragOver(idx)}
              onDrop={handleDrop(idx)}
              className={`transition-opacity ${dragIndex === idx ? 'opacity-40' : ''} ${
                overIndex === idx && dragIndex !== null && dragIndex !== idx
                  ? 'outline-text-primary/30 outline-2 -outline-offset-2'
                  : ''
              }`}
            >
              <SessionEditorItem
                session={session}
                editable={!readOnly}
                onChange={(updated) =>
                  setEditingSessions((prev) => (prev ?? []).map((s, i) => (i === idx ? updated : s)))
                }
                onRemove={() =>
                  setEditingSessions((prev) => (prev ?? []).filter((_, i) => i !== idx))
                }
                onHandleDragStart={handleDragStart(idx)}
                onHandleDragEnd={handleDragEnd}
              />
            </div>
          ))}

          {!readOnly && (
            <button
              type="button"
              onClick={addSession}
              className="text-text-secondary hover:bg-msg-hover hover:text-text-primary flex w-full items-center gap-2 px-2 py-3 text-sm transition-colors"
            >
              <Plus size={14} /> 세션 추가
            </button>
          )}
        </div>
      )}
    </div>
  );
}
