'use client';

import {
  Camera,
  CameraOff,
  Clock,
  Mic,
  MicOff,
  Plus,
  Target,
  Trash2,
  Users,
  Video,
} from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import { useEffect, useMemo, useState } from 'react';

import { Button, toast } from '@/components/common';
import { useConnectedMembers } from '@/hooks/useConnectedMembers';
import { useMeetings } from '@/hooks/useMeetings';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';
import { ApiError } from '@/lib/api';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

// ─── 5분 전 입장 판단 ────────────────────────────────────────────
function useCanJoin(startAt: string | undefined) {
  const [now, setNow] = useState(Date.now());

  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 10_000);
    return () => clearInterval(id);
  }, []);

  if (!startAt) return { canJoin: true, minutesLeft: 0 };

  const start = new Date(startAt).getTime();
  const diff = start - now;
  const minutesLeft = Math.ceil(diff / 60_000);
  const canJoin = diff <= 5 * 60_000; // 5분 이내이면 입장 가능

  return { canJoin, minutesLeft };
}

// ─── 참가자 아바타 ───────────────────────────────────────────────
function ParticipantAvatar({
  role,
  micEnabled,
  camEnabled,
}: {
  role: string;
  micEnabled: boolean;
  camEnabled: boolean;
}) {
  return (
    <div className="bg-bg-secondary flex items-center gap-3 rounded-lg p-3">
      <div className="bg-bg-active flex h-9 w-9 shrink-0 items-center justify-center rounded-full">
        <Users size={16} className="text-text-secondary" />
      </div>
      <div className="min-w-0 flex-1">
        <p className="text-text-primary truncate text-sm font-medium">
          {role === 'HOST' ? '호스트' : '참가자'}
        </p>
        <div className="mt-0.5 flex gap-2">
          {micEnabled ? (
            <Mic size={12} className="text-success" />
          ) : (
            <MicOff size={12} className="text-error" />
          )}
          {camEnabled ? (
            <Camera size={12} className="text-success" />
          ) : (
            <CameraOff size={12} className="text-text-muted" />
          )}
        </div>
      </div>
      <span className="text-text-muted bg-bg-active rounded-full px-2 py-0.5 text-[10px]">
        {role === 'HOST' ? 'HOST' : 'MEMBER'}
      </span>
    </div>
  );
}

// ─── 세션 편집 아이템 ─────────────────────────────────────────────
interface SessionItem {
  topic: string;
  durationMinutes: number;
  goals: string[];
}

function SessionEditorItem({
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

// ─── 메인 페이지 ─────────────────────────────────────────────────
export default function MeetingEntryPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  // 회의 목록 캐시에서 현재 회의 정보 추출
  const { data: meetings = [] } = useMeetings(projectId);
  const meeting = useMemo(() => meetings.find((m) => String(m.id) === meetingId), [meetings, meetingId]);

  const { data: sessionsData, saveSessions, isSaving } = useMeetingSessions(meetingId);
  const { data: connectedData } = useConnectedMembers(meetingId);

  const { isMicOn, isCamOn, setMicOn, setCamOn } = useMeetingSettingsStore();

  const toggleMic = () => setMicOn(!isMicOn);
  const toggleCam = () => setCamOn(!isCamOn);

  // 로컬 세션 편집 상태
  const [editingSessions, setEditingSessions] = useState<SessionItem[]>([]);
  const [isEditing, setIsEditing] = useState(false);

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

  // 현재 로그인 유저의 role 파악 (connected-member 중 자신을 찾는 대신, join 이전이므로 sessions 기반으로 불가 → 회의 목록의 hostName 사용)
  // 단순화: join API를 호출하지 않으므로 호스트 판별을 위해 별도 플래그를 사용하지 않고,
  // 현재는 항상 편집 UI를 표시하되 저장 시 403이면 안내 메시지를 표시하는 방식으로 처리

  const { canJoin, minutesLeft } = useCanJoin(meeting?.startAt ?? sessionsData?.startAt);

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

  const handleJoin = () => {
    router.push(`/projects/${projectId}/meetings/${meetingId}`);
  };

  const addSession = () => {
    setEditingSessions((prev) => [
      ...prev,
      { topic: '', durationMinutes: 10, goals: [] },
    ]);
  };

  const connectedParticipants = connectedData?.participants ?? [];

  return (
    <div className="bg-bg-tertiary min-h-full p-6">
      {/* 상단 제목 */}
      <div className="mb-6">
        <h1 className="text-text-primary text-xl font-bold">
          {meeting?.title ?? '회의 준비'}
        </h1>
        {(meeting?.startAt ?? sessionsData?.startAt) && (
          <p className="text-text-secondary mt-1 text-sm">
            시작:{' '}
            {new Date(meeting?.startAt ?? sessionsData?.startAt ?? '').toLocaleString('ko-KR', {
              year: 'numeric',
              month: 'long',
              day: 'numeric',
              hour: '2-digit',
              minute: '2-digit',
            })}
          </p>
        )}
      </div>

      <div className="flex flex-col gap-6 lg:flex-row">
        {/* ── 좌측: 접속자 목록 ── */}
        <div className="flex flex-col gap-4 lg:w-72 lg:shrink-0">
          <div className="bg-bg-primary shadow-card rounded-lg p-4">
            <h2 className="text-text-primary mb-3 flex items-center gap-2 text-sm font-semibold">
              <Users size={15} />
              현재 접속자{' '}
              <span className="text-text-secondary font-normal">({connectedParticipants.length}명)</span>
            </h2>

            {connectedParticipants.length === 0 ? (
              <p className="text-text-muted text-xs">아직 아무도 입장하지 않았습니다.</p>
            ) : (
              <div className="flex flex-col gap-2">
                {connectedParticipants.map((p) => (
                  <ParticipantAvatar
                    key={p.participantId}
                    role={p.role}
                    micEnabled={p.micEnabled}
                    camEnabled={p.camEnabled}
                  />
                ))}
              </div>
            )}
          </div>

          {/* 입장 설정 카드 */}
          <div className="bg-bg-primary shadow-card rounded-lg p-4">
            <h2 className="text-text-primary mb-3 text-sm font-semibold">입장 전 설정</h2>

            <div className="flex flex-col gap-2">
              {/* 마이크 */}
              <button
                type="button"
                onClick={toggleMic}
                className={`flex items-center justify-between rounded-lg px-3 py-2.5 transition-colors ${
                  isMicOn ? 'bg-bg-secondary' : 'bg-error/10'
                }`}
              >
                <span className="text-text-primary flex items-center gap-2 text-sm">
                  {isMicOn ? (
                    <Mic size={15} className="text-success" />
                  ) : (
                    <MicOff size={15} className="text-error" />
                  )}
                  마이크
                </span>
                <span className={`text-xs font-medium ${isMicOn ? 'text-success' : 'text-error'}`}>
                  {isMicOn ? 'ON' : 'OFF'}
                </span>
              </button>

              {/* 카메라 */}
              <button
                type="button"
                onClick={toggleCam}
                className={`flex items-center justify-between rounded-lg px-3 py-2.5 transition-colors ${
                  isCamOn ? 'bg-bg-secondary' : 'bg-error/10'
                }`}
              >
                <span className="text-text-primary flex items-center gap-2 text-sm">
                  {isCamOn ? (
                    <Camera size={15} className="text-success" />
                  ) : (
                    <CameraOff size={15} className="text-text-muted" />
                  )}
                  카메라
                </span>
                <span className={`text-xs font-medium ${isCamOn ? 'text-success' : 'text-text-muted'}`}>
                  {isCamOn ? 'ON' : 'OFF'}
                </span>
              </button>
            </div>

            {/* 입장 버튼 영역 */}
            <div className="mt-4">
              {!canJoin && minutesLeft > 5 && (
                <div className="bg-warning/10 text-warning mb-3 rounded-lg px-3 py-2 text-xs">
                  <Clock size={12} className="mr-1 inline" />
                  회의 시작 {minutesLeft}분 전입니다. 시작 5분 전부터 입장할 수 있습니다.
                </div>
              )}

              <Button
                onClick={handleJoin}
                disabled={!canJoin}
                className="flex w-full items-center justify-center gap-2"
              >
                <Video size={15} />
                회의 입장하기
              </Button>
            </div>
          </div>
        </div>

        {/* ── 우측: 세션 설계 ── */}
        <div className="bg-bg-primary shadow-card flex-1 rounded-lg p-4">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-text-primary text-sm font-semibold">
              세션 계획
              {sessionsData && (
                <span className="text-text-muted ml-2 font-normal">
                  총 {sessionsData.sessions.reduce((s, t) => s + t.durationMinutes, 0)}분
                </span>
              )}
            </h2>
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
          </div>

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
                    setEditingSessions((prev) =>
                      prev.map((s, i) => (i === idx ? updated : s)),
                    )
                  }
                  onRemove={() =>
                    setEditingSessions((prev) => prev.filter((_, i) => i !== idx))
                  }
                />
              ))}

              {isEditing && (
                <button
                  type="button"
                  onClick={addSession}
                  className="border-border text-text-secondary hover:bg-bg-hover flex w-full items-center justify-center gap-2 rounded-lg border border-dashed py-3 text-sm transition-colors"
                >
                  <Plus size={14} /> 세션 추가
                </button>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
