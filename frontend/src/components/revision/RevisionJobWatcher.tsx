'use client';

import { useRouter } from 'next/navigation';
import { useEffect, useRef } from 'react';

import { toast } from '@/components/common';
import { useRevisionSuggestions } from '@/hooks/useDocumentRevisions';
import { useRevisionWatchStore, WatchedRevisionJob } from '@/store/useRevisionWatchStore';

/** 잡 하나를 폴링하다 끝나면 알리고 감시를 해제한다 */
function JobWatch({ projectId, meetingId }: WatchedRevisionJob) {
  const router = useRouter();
  const { data: suggestions } = useRevisionSuggestions(projectId, meetingId);
  const notifiedRef = useRef(false);

  useEffect(() => {
    if (notifiedRef.current || !suggestions || suggestions.length === 0) return;
    const inProgress = suggestions.some(
      (s) => s.status === 'PENDING' || s.status === 'PROCESSING',
    );
    if (inProgress) return;

    notifiedRef.current = true;
    const completed = suggestions.filter((s) => s.status === 'COMPLETED').length;
    const body =
      completed > 0 ? `제안 ${completed}건이 검토를 기다려요.` : '갱신 제안 생성에 실패했어요.';
    const url = `/projects/${projectId}/minutes/${meetingId}?tab=revision`;

    // 브라우저 밖(다른 탭·다른 앱)에 있으면 OS 알림, 앱 안이면 토스트
    if (document.hidden && 'Notification' in window && Notification.permission === 'granted') {
      const notification = new Notification('문서 갱신이 끝났어요', { body });
      notification.onclick = () => {
        window.focus();
        router.push(url);
        notification.close();
      };
    } else if (completed > 0) {
      toast.success(`문서 갱신이 끝났어요 — ${body}`);
    } else {
      toast.error(`문서 갱신 — ${body}`);
    }
    useRevisionWatchStore.getState().unwatch(meetingId);
  }, [suggestions, projectId, meetingId, router]);

  return null;
}

/**
 * 화면 없는 전역 배선 — 갱신 잡(문서당 1~2분)을 페이지 밖에서도 폴링해
 * 완료를 알린다. 감시 대상은 갱신 요청 시점에 스토어에 등록된다.
 */
export default function RevisionJobWatcher() {
  const watched = useRevisionWatchStore((state) => state.watched);
  return (
    <>
      {Object.values(watched).map((job) => (
        <JobWatch key={job.meetingId} {...job} />
      ))}
    </>
  );
}
