'use client';

import { Clock, GripVertical, Plus, Target, Trash2, X } from 'lucide-react';
import { useRef } from 'react';

export interface SessionItem {
  topic: string;
  durationMinutes: number;
  goals: string[];
}

export function SessionEditorItem({
  session,
  editable,
  onChange,
  onRemove,
  onHandleDragStart,
  onHandleDragEnd,
}: {
  session: SessionItem;
  editable: boolean;
  onChange: (updated: SessionItem) => void;
  onRemove: () => void;
  /** 좌측 핸들에서만 드래그가 시작된다 — 실제 순서 변경 로직은 부모(목록)가 갖는다 */
  onHandleDragStart?: (e: React.DragEvent) => void;
  onHandleDragEnd?: () => void;
}) {
  const rowRef = useRef<HTMLDivElement>(null);

  const setGoal = (i: number, value: string) =>
    onChange({ ...session, goals: session.goals.map((g, gi) => (gi === i ? value : g)) });

  const addGoalField = () => {
    if (session.goals.length >= 10) return;
    onChange({ ...session, goals: [...session.goals, ''] });
  };

  const removeGoal = (i: number) =>
    onChange({ ...session, goals: session.goals.filter((_, gi) => gi !== i) });

  if (!editable) {
    return (
      <div className="border-border border-b px-2 py-4">
        <div className="mb-2 flex items-start justify-between gap-2">
          <h4 className="text-text-primary text-sm font-semibold">{session.topic || '(제목 없음)'}</h4>
          <span className="text-text-secondary flex shrink-0 items-center gap-1 text-xs">
            <Clock size={11} /> {session.durationMinutes}분
          </span>
        </div>
        {session.goals.length > 0 && (
          <ul className="flex flex-col gap-1">
            {session.goals.map((g, i) => (
              <li key={i} className="text-text-secondary flex items-start gap-1.5 text-xs">
                <Target size={10} className="mt-0.5 shrink-0" />
                {g}
              </li>
            ))}
          </ul>
        )}
      </div>
    );
  }

  // 목표 입력칸은 항상 최소 1개 — 마지막 한 칸의 삭제 버튼을 숨겨서 0개로 못 내려가게 한다.
  // 그래야 "빈 칸 하나는 항상 열려 있다"가 데이터 모델(goals 배열 길이)로 그대로 보장된다.
  const goals = session.goals.length > 0 ? session.goals : [''];

  return (
    // 회의록 목록과 같은 플랫 행 — 카드 테두리·배경 없이 구분선 하나로 다음 세션과 나뉜다.
    <div
      ref={rowRef}
      className="border-border hover:bg-msg-hover group flex items-start gap-3 border-b px-2 py-4 transition-colors"
    >
      {/* 핸들. draggable 이 이 아이콘 하나뿐이라 카드 어디를 눌러도 드래그가 시작되지 않고
          오직 여기서 잡을 때만 시작된다 — 브라우저가 보장한다. 다만 실제로 끌리는 모습은
          이 작은 아이콘이 아니라 행 전체여야 하므로 setDragImage 로 바꿔치기한다. */}
      <span
        draggable
        onDragStart={(e) => {
          if (rowRef.current) {
            const rect = rowRef.current.getBoundingClientRect();
            e.dataTransfer.setDragImage(rowRef.current, e.clientX - rect.left, e.clientY - rect.top);
          }
          onHandleDragStart?.(e);
        }}
        onDragEnd={onHandleDragEnd}
        title="드래그해서 순서 변경"
        className="text-text-muted mt-1.5 shrink-0 cursor-grab active:cursor-grabbing"
      >
        <GripVertical size={16} />
      </span>

      {/* relative + pr-8: 삭제 버튼이 이 안쪽에 절대 위치로 뜬다. 제목 행의 오른쪽 끝(진행
          시간 박스)과 아래 목표 행들의 오른쪽 끝(추가 버튼·입력칸)이 전부 이 pr-8 안쪽
          경계에서 끝나므로, 자리를 차지하는 요소 없이도 둘의 끝선이 저절로 맞는다. */}
      <div className="relative flex min-w-0 flex-1 flex-col gap-2.5 pr-8">
        <button
          type="button"
          onClick={onRemove}
          title="세션 삭제"
          className="text-text-muted hover:bg-error/10 hover:text-error absolute top-0 right-0 rounded p-1.5 opacity-0 transition-opacity group-hover:opacity-100"
        >
          <Trash2 size={14} />
        </button>

        {/* 제목(헤딩 대신 직접 입력) · 진행 시간 */}
        <div className="flex items-center gap-2">
          <input
            placeholder="세션 제목을 입력하세요"
            value={session.topic}
            onChange={(e) => onChange({ ...session, topic: e.target.value })}
            className="border-border placeholder:text-text-muted placeholder:font-normal text-text-primary focus:border-text-primary min-w-0 flex-1 rounded-md border px-2.5 py-1.5 text-sm font-semibold focus:outline-none"
          />
          <div className="border-border flex shrink-0 items-center gap-1 rounded-md border px-2 py-1.5">
            <Clock size={13} className="text-text-secondary shrink-0" />
            <input
              type="number"
              min={3}
              value={session.durationMinutes}
              onChange={(e) =>
                onChange({ ...session, durationMinutes: Math.max(3, Number(e.target.value)) })
              }
              className="text-text-primary w-8 bg-transparent text-right text-sm focus:outline-none"
            />
            <span className="text-text-secondary text-xs">분</span>
          </div>
        </div>

        {/* 목표 — 기본 1칸, 레이블 옆 + 버튼을 눌러야 한 칸 늘어난다 */}
        <div className="flex flex-col gap-1">
          <div className="flex items-center justify-between">
            <p className="text-text-secondary text-xs">목표 ({session.goals.length}/10)</p>
            {session.goals.length < 10 && (
              <button
                type="button"
                onClick={addGoalField}
                title="목표 칸 추가"
                className="text-text-secondary hover:bg-msg-hover hover:text-text-primary flex items-center gap-1 rounded px-1 py-0.5 text-xs transition-colors"
              >
                <Plus size={13} /> 목표 추가
              </button>
            )}
          </div>
          {goals.map((g, i) => (
            <div key={i} className="flex items-center gap-1.5">
              <Target size={11} className="text-text-muted shrink-0" />
              <input
                value={g}
                onChange={(e) => setGoal(i, e.target.value)}
                placeholder={`목표 ${i + 1}`}
                className="border-border placeholder:text-text-muted text-text-primary focus:border-text-primary min-w-0 flex-1 rounded-md border px-2 py-1 text-xs focus:outline-none"
              />
              {goals.length > 1 && (
                <button
                  type="button"
                  onClick={() => removeGoal(i)}
                  title="목표 삭제"
                  className="text-text-muted hover:text-error shrink-0"
                >
                  <X size={13} />
                </button>
              )}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
