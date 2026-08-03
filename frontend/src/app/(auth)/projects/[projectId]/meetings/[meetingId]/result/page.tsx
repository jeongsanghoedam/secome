'use client';

import { useParams } from 'next/navigation';

import { Loader } from '@/components/common';
import { useMeetingDetail } from '@/hooks/useMeetings';

export default function MeetingResultPage() {
  const { meetingId } = useParams<{ projectId: string; meetingId: string }>();
  const { data: meeting, isLoading } = useMeetingDetail(meetingId);

  if (isLoading) {
    return (
      <div className="bg-bg-tertiary flex min-h-full items-center justify-center p-6">
        <Loader label="회의 정보를 불러오는 중" />
      </div>
    );
  }

  return (
    <div className="bg-bg-tertiary flex min-h-full items-start justify-center p-6">
      <div className="bg-bg-primary shadow-card border-border w-full max-w-5xl rounded-xl border p-6">
        <h1 className="text-text-primary text-2xl font-bold">{meeting?.title ?? '회의 결과'}</h1>
        <p className="text-text-secondary mt-2 text-sm">회의가 종료되었습니다.</p>

        {/* TODO: 회의 대화 로그, AI 회의록, 기존 문서 갱신이 여기에 붙는다 */}
        <div className="text-text-muted border-border mt-6 flex h-64 items-center justify-center rounded-lg border-2 border-dashed text-sm">
          회의 대화 로그와 회의록 기능이 준비 중입니다.
        </div>
      </div>
    </div>
  );
}
