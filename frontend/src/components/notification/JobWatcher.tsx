'use client';

import { useRouter } from 'next/navigation';
import { useEffect, useRef } from 'react';

import { toast } from '@/components/common';
import { useRevisionSuggestions } from '@/hooks/useDocumentRevisions';
import { useMinutes } from '@/hooks/useMinutes';
import { isTranscriptSettled, useTranscript } from '@/hooks/useTranscript';
import { useJobWatchStore, type WatchedJob } from '@/store/useJobWatchStore';
import { notify } from '@/store/useNotificationStore';

interface JobResult {
  tone: 'success' | 'error';
  title: string;
  body: string;
  href: string;
}

/**
 * 완료를 알리는 공통 경로 — 토스트(+링크)와 벨에 함께 남기고, 사용자가 브라우저 밖에
 * 있으면 OS 알림까지 띄운다. 감시는 알린 뒤 스스로 해제한다.
 *
 * `dataUpdatedAt` 은 판정에 쓴 응답이 **감시 등록보다 나중에** 도착했는지 확인하는 용도다.
 * 이 검사가 없으면 캐시에 남은 지난 라운드 결과로 즉시 완료를 알리고 감시를 풀어버려,
 * 진짜 완료는 아무도 알리지 않는다.
 */
function useAnnounce(job: WatchedJob, result: JobResult | null, dataUpdatedAt: number) {
  const router = useRouter();
  const announcedRef = useRef(false);

  useEffect(() => {
    if (!result || announcedRef.current || dataUpdatedAt < job.since) return;
    announcedRef.current = true;

    const { tone, title, body, href } = result;

    // 벨에는 항상 쌓는다 — 토스트를 놓쳐도 나중에 확인할 수 있어야 한다
    notify[tone]({ id: job.id, title, body, href });

    if (document.hidden && 'Notification' in window && Notification.permission === 'granted') {
      const notification = new Notification(title, { body });
      notification.onclick = () => {
        window.focus();
        router.push(href);
        notification.close();
      };
    } else {
      toast[tone](`${title} — ${body}`, { id: job.id, href });
    }

    useJobWatchStore.getState().unwatch(job.id);
  }, [result, dataUpdatedAt, job.id, job.since, router]);
}

/** 문서 갱신 잡 — 제안이 모두 진행 중이 아니게 되면 끝난 것이다 */
function RevisionWatch({ job }: { job: WatchedJob }) {
  const { data: suggestions, dataUpdatedAt } = useRevisionSuggestions(job.projectId, job.meetingId);

  let result: JobResult | null = null;
  if (suggestions && suggestions.length > 0) {
    const inProgress = suggestions.some((s) => s.status === 'PENDING' || s.status === 'PROCESSING');
    if (!inProgress) {
      const completed = suggestions.filter((s) => s.status === 'COMPLETED').length;
      result = {
        tone: completed > 0 ? 'success' : 'error',
        title: '문서 갱신이 끝났어요',
        body:
          completed > 0 ? `제안 ${completed}건이 검토를 기다려요.` : '갱신 제안 생성에 실패했어요.',
        href: `/projects/${job.projectId}/minutes/${job.meetingId}?tab=revision`,
      };
    }
  }

  useAnnounce(job, result, dataUpdatedAt);
  return null;
}

/** AI 회의록 생성 — 없던 회의록이 생기면 끝난 것이다 */
function MinutesWatch({ job }: { job: WatchedJob }) {
  // background: 탭이 숨겨져 있어도 폴링을 이어간다 — OS 알림은 그때만 의미가 있다
  const { data: minutes, dataUpdatedAt } = useMinutes(job.meetingId, { background: true });

  useAnnounce(
    job,
    minutes
      ? {
          tone: 'success',
          title: '회의록이 준비됐어요',
          body: job.label ? `'${job.label}' 회의록을 확인해 보세요.` : '회의록을 확인해 보세요.',
          href: `/projects/${job.projectId}/minutes/${job.meetingId}`,
        }
      : null,
    dataUpdatedAt,
  );
  return null;
}

/** 회의 대화 로그(STT) — 회의 종료 후 변환이 끝나면 알린다 */
function TranscriptWatch({ job }: { job: WatchedJob }) {
  const { data, dataUpdatedAt } = useTranscript(job.meetingId);
  const status = data?.pages.at(-1)?.status;

  let result: JobResult | null = null;
  if (isTranscriptSettled(status)) {
    const href = `/projects/${job.projectId}/minutes/${job.meetingId}?tab=transcript`;
    result =
      status === 'FAILED'
        ? {
            tone: 'error',
            title: '대화 로그를 만들지 못했어요',
            body: '녹음 변환이 실패했습니다.',
            href,
          }
        : {
            tone: 'success',
            title: '대화 로그가 준비됐어요',
            body:
              status === 'PARTIAL'
                ? '일부 구간이 유실됐지만 남은 기록을 볼 수 있어요.'
                : '이제 회의록을 만들 수 있어요.',
            href,
          };
  }

  useAnnounce(job, result, dataUpdatedAt);
  return null;
}

const WATCHERS = {
  revision: RevisionWatch,
  minutes: MinutesWatch,
  transcript: TranscriptWatch,
} as const;

/**
 * 화면 없는 전역 배선 — 긴 작업(문서 갱신·AI 회의록·대화 로그 변환)을 페이지 밖에서도
 * 폴링해 완료를 알린다. 감시 대상은 작업을 시작할 때 useJobWatchStore 에 등록된다.
 */
export default function JobWatcher() {
  const watched = useJobWatchStore((state) => state.watched);

  useEffect(() => {
    // 저장된 감시는 앱보다 오래 산다 — 서버가 잡을 잃어버렸다면 세션마다 폴링만 남는다
    useJobWatchStore.getState().prune();
  }, []);

  return (
    <>
      {Object.values(watched).map((job) => {
        const Watch = WATCHERS[job.type];
        // 저장된 종류가 코드에서 사라졌을 수 있다 — 크래시 대신 건너뛴다(오래되면 prune 이 버린다)
        return Watch ? <Watch key={job.id} job={job} /> : null;
      })}
    </>
  );
}
