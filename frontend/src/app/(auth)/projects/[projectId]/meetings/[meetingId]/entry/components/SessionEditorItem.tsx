'use client';

import { Clock, Plus, Target, Trash2 } from 'lucide-react';
import { useState } from 'react';

import { Button } from '@/components/common';

export interface SessionItem {
  topic: string;
  durationMinutes: number;
  goals: string[];
}

export function SessionEditorItem({
  session,
  index,
  editable,
  onChange,
  onRemove,
}: {
  session: SessionItem;
  index: number;
  editable: boolean;
  onChange: (updated: SessionItem) => void;
  onRemove: () => void;
}) {
  const [goalInput, setGoalInput] = useState('');

  const addGoal = () => {
    if (!goalInput.trim() || session.goals.length >= 10) return;
    onChange({ ...session, goals: [...session.goals, goalInput.trim()] });
    setGoalInput('');
  };

  if (!editable) {
    return (
      <div className="border-border rounded-lg border p-4">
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

  return (
    <div className="border-border rounded-lg border p-4">
      <div className="mb-3 flex items-center justify-between gap-2">
        <span className="text-text-muted text-xs">세션 {index + 1}</span>
        <button
          type="button"
          onClick={onRemove}
          className="text-error hover:bg-error/10 rounded p-1 transition-colors"
        >
          <Trash2 size={14} />
        </button>
      </div>

      <div className="flex flex-col gap-2">
        <input
          placeholder="세션 주제"
          value={session.topic}
          onChange={(e) => onChange({ ...session, topic: e.target.value })}
          className="border-border placeholder:text-text-muted text-text-primary focus:border-text-primary w-full rounded-md border px-3 py-1.5 text-sm focus:outline-none"
        />

        <div className="flex items-center gap-2">
          <label className="text-text-secondary shrink-0 text-xs">진행 시간(분)</label>
          <input
            type="number"
            min={3}
            value={session.durationMinutes}
            onChange={(e) =>
              onChange({ ...session, durationMinutes: Math.max(3, Number(e.target.value)) })
            }
            className="border-border text-text-primary focus:border-text-primary w-20 rounded-md border px-2 py-1 text-sm focus:outline-none"
          />
        </div>

        {/* 목표 태그 */}
        <div className="flex flex-col gap-1.5">
          <p className="text-text-secondary text-xs">목표 ({session.goals.length}/10)</p>
          {session.goals.length > 0 && (
            <div className="flex flex-wrap gap-1">
              {session.goals.map((g, i) => (
                <span
                  key={i}
                  className="bg-bg-secondary text-text-primary flex items-center gap-1 rounded-full px-2 py-0.5 text-xs"
                >
                  {g}
                  <button
                    type="button"
                    onClick={() =>
                      onChange({ ...session, goals: session.goals.filter((_, gi) => gi !== i) })
                    }
                    className="text-text-muted hover:text-error ml-0.5"
                  >
                    ×
                  </button>
                </span>
              ))}
            </div>
          )}
          {session.goals.length < 10 && (
            <div className="flex gap-1">
              <input
                placeholder="목표 추가"
                value={goalInput}
                onChange={(e) => setGoalInput(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && (e.preventDefault(), addGoal())}
                className="border-border placeholder:text-text-muted text-text-primary focus:border-text-primary min-w-0 flex-1 rounded-md border px-2 py-1 text-xs focus:outline-none"
              />
              <Button type="button" variant="secondary" size="sm" onClick={addGoal}>
                <Plus size={12} />
              </Button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
