'use client';

import { Clock } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import { useState } from 'react';

import { useCanJoin } from '@/hooks/useCanJoin';
import { useConnectedMembers } from '@/hooks/useConnectedMembers';
import { useMeetingDetail } from '@/hooks/useMeetings';
import { useMeetingSessions } from '@/hooks/useMeetingSessions';

import { EntryActionBar } from './components/EntryActionBar';
import { ParticipantsPanel } from './components/ParticipantsPanel';
import { SessionPlanPanel } from './components/SessionPlanPanel';

export default function MeetingEntryPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  const { data: meeting } = useMeetingDetail(meetingId);
  const { data: connectedData } = useConnectedMembers(meetingId);
  const connectedMembers = connectedData?.connectedMembers ?? [];

  // SessionPlanPanel도 같은 쿼리 키로 세션을 불러오므로 캐시를 공유한다.
  // 여기서는 상단 헤더의 시작 시각(startAt) fallback 용도로만 쓴다.
  const { data: sessionsData } = useMeetingSessions(meetingId);
  const startAt = meeting?.startAt ?? sessionsData?.startAt;
  const { canJoin, minutesLeft } = useCanJoin(startAt);
  
  const [activeTab, setActiveTab] = useState<'SESSION' | 'REFERENCES'>('SESSION');

  const handleJoin = () => {
    router.push(`/projects/${projectId}/meetings/${meetingId}`);
  };

  return (
    <div className="bg-bg-tertiary min-h-full p-6 flex justify-center items-start lg:items-center">
      <div className="bg-bg-primary shadow-card border border-border rounded-xl w-full max-w-5xl flex flex-col">
        {/* 상단 제목 */}
        <div className="p-6 border-b border-border bg-bg-secondary/30 rounded-t-xl">
          <div className="flex items-center gap-4">
            <h1 className="text-text-primary text-2xl font-bold">{meeting?.title ?? '회의 준비'}</h1>
            {meeting?.status === 'CANCELED' && (
              <span className="bg-error/10 text-error rounded-full px-2.5 py-1 text-xs font-medium">취소됨</span>
            )}
          </div>
          
          <div className="flex items-center justify-between mt-2">
            {startAt && (
              <p className="text-text-secondary text-sm">
                시작:{' '}
                {new Date(startAt).toLocaleString('ko-KR', {
                  year: 'numeric',
                  month: 'long',
                  day: 'numeric',
                  hour: '2-digit',
                  minute: '2-digit',
                })}
              </p>
            )}
            
            {!canJoin && minutesLeft > 5 && meeting?.status !== 'CANCELED' && (
              <div className="bg-warning/10 text-warning rounded-lg px-3 py-1.5 text-xs font-medium">
                <Clock size={12} className="mr-1 mb-0.5 inline" />
                시작 {minutesLeft}분 전 (시작 5분 전부터 입장 가능)
              </div>
            )}
          </div>
        </div>

        <div className="flex flex-col lg:flex-row min-h-[450px]">
          {/* ── 좌측: 참가자 ── */}
          <div className="flex flex-col lg:w-72 lg:shrink-0 border-b lg:border-b-0 lg:border-r border-border bg-bg-secondary/10">
            <div className="p-6 flex-1 h-[400px]">
              <ParticipantsPanel participants={meeting?.participants ?? []} connectedMembers={connectedMembers} />
            </div>
          </div>

          {/* ── 우측: 회의 준비 ── */}
          <div className="flex-1 flex flex-col bg-bg-primary relative">
            <div className="flex justify-between items-center border-b border-border px-6 pt-4">
              <div className="flex">
                <button
                  className={`pb-3 px-2 text-sm font-medium border-b-2 transition-colors ${
                    activeTab === 'SESSION'
                      ? 'border-text-primary text-text-primary'
                      : 'border-transparent text-text-muted hover:text-text-secondary'
                  }`}
                  onClick={() => setActiveTab('SESSION')}
                >
                  세션 설계
                </button>
                <button
                  className={`pb-3 px-2 ml-4 text-sm font-medium border-b-2 transition-colors ${
                    activeTab === 'REFERENCES'
                      ? 'border-text-primary text-text-primary'
                      : 'border-transparent text-text-muted hover:text-text-secondary'
                  }`}
                  onClick={() => setActiveTab('REFERENCES')}
                >
                  참고 문서
                </button>
              </div>
              <div id="session-action-portal" className="pb-3"></div>
            </div>
            
            <div className="flex-1 p-6 flex flex-col overflow-y-auto">
              {activeTab === 'SESSION' ? (
                <SessionPlanPanel meetingId={meetingId} />
              ) : (
                <div className="flex-1 flex items-center justify-center text-text-muted text-sm border-2 border-dashed border-border rounded-lg">
                  참고 문서 기능은 준비 중입니다.
                </div>
              )}
            </div>
          </div>
        </div>

        {/* ── 하단: 액션 바 ── */}
        <EntryActionBar 
          startAt={startAt} 
          participants={meeting?.participants ?? []}
          meetingStatus={meeting?.status}
          onJoin={handleJoin} 
        />
      </div>
    </div>
  );
}
