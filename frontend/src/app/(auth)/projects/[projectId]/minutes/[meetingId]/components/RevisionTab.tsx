'use client';

import { useQueryClient } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, FilePen } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useMemo, useState } from 'react';

import { Badge, Button, Loader } from '@/components/common';
import {
  REVISION_RECOMMENDATIONS_QUERY_KEY,
  revisionErrorMessage,
  RevisionStatus,
  RevisionSuggestion,
  useApplySuggestion,
  useCreateRevisionJob,
  useRejectSuggestion,
  useRevisionRecommendations,
  useRevisionSuggestions,
} from '@/hooks/useDocumentRevisions';
import { DOCUMENT_CATEGORY_LABELS } from '@/hooks/useDocuments';
import { useMinutes } from '@/hooks/useMinutes';
import { DiffLine, diffLines } from '@/lib/lineDiff';
import { useRevisionWatchStore } from '@/store/useRevisionWatchStore';

const STATUS_BADGE: Record<
  RevisionStatus,
  { label: string; variant: 'default' | 'success' | 'warning' | 'error' | 'outline' }
> = {
  PENDING: { label: '대기 중', variant: 'default' },
  PROCESSING: { label: '작성 중', variant: 'default' },
  COMPLETED: { label: '검토 대기', variant: 'warning' },
  FAILED: { label: '실패', variant: 'error' },
  APPLIED: { label: '반영됨', variant: 'success' },
  REJECTED: { label: '거절됨', variant: 'outline' },
};

/** 변경 없는 긴 구간은 앞뒤 이만큼만 남기고 접는다 — diff 의 목적은 바뀐 곳을 보는 것 */
const CONTEXT_LINES = 3;

type DiffRow = { kind: 'line'; line: DiffLine } | { kind: 'skip'; count: number };

/** 원문↔제안 줄 단위 diff — "어떤 문서를 어떻게 바꿀지"를 보여주는 화면 */
function DiffView({ before, after }: { before: string; after: string }) {
  const rows = useMemo<DiffRow[]>(() => {
    const lines = diffLines(before, after);
    const out: DiffRow[] = [];
    let i = 0;
    while (i < lines.length) {
      if (lines[i].type !== 'same') {
        out.push({ kind: 'line', line: lines[i] });
        i += 1;
        continue;
      }
      let j = i;
      while (j < lines.length && lines[j].type === 'same') j += 1;
      // 문서 가장자리는 컨텍스트가 한쪽만 필요하다
      const head = i === 0 ? 0 : CONTEXT_LINES;
      const tail = j === lines.length ? 0 : CONTEXT_LINES;
      if (j - i > head + tail + 1) {
        for (let k = i; k < i + head; k += 1) out.push({ kind: 'line', line: lines[k] });
        out.push({ kind: 'skip', count: j - i - head - tail });
        for (let k = j - tail; k < j; k += 1) out.push({ kind: 'line', line: lines[k] });
      } else {
        for (let k = i; k < j; k += 1) out.push({ kind: 'line', line: lines[k] });
      }
      i = j;
    }
    return out;
  }, [before, after]);

  return (
    <div className="border-border max-h-96 overflow-y-auto rounded-md border text-xs">
      {rows.map((row, index) =>
        row.kind === 'skip' ? (
          <p key={index} className="bg-bg-tertiary text-text-secondary px-3 py-1 text-center">
            ⋯ 변경 없는 {row.count}줄 ⋯
          </p>
        ) : (
          <p
            key={index}
            className={`px-3 py-0.5 break-words whitespace-pre-wrap ${
              row.line.type === 'added'
                ? 'bg-success/10'
                : row.line.type === 'removed'
                  ? 'bg-error/10'
                  : ''
            }`}
          >
            <span className="text-text-muted mr-2 select-none">
              {row.line.type === 'added' ? '+' : row.line.type === 'removed' ? '-' : ' '}
            </span>
            {row.line.text}
          </p>
        ),
      )}
    </div>
  );
}

/** 추천 목록에서 갱신할 문서를 고르는 인라인 패널. 추천은 열릴 때 한 번 받는다(nano, 1~5초). */
function RecommendationPicker({
  projectId,
  meetingId,
  onDone,
}: {
  projectId: string;
  meetingId: string;
  onDone: () => void;
}) {
  const { data: recommendations, isLoading, isError, error } = useRevisionRecommendations(
    projectId,
    meetingId,
  );
  const { mutate: createJob, isPending } = useCreateRevisionJob(projectId, meetingId);

  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [initialized, setInitialized] = useState(false);

  // 추천이 도착하면 전부 체크해 둔다 — 추천 목록이니 기본은 수락이고, 여기서 빼고 넣는다
  useEffect(() => {
    if (recommendations && !initialized) {
      setSelected(new Set(recommendations.map((r) => r.documentId)));
      setInitialized(true);
    }
  }, [recommendations, initialized]);

  const toggle = (documentId: string) =>
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(documentId)) {
        next.delete(documentId);
      } else {
        next.add(documentId);
      }
      return next;
    });

  const submit = () => {
    // 요청 버튼 클릭 = 사용자 제스처 — 완료 알림용 권한을 여기서만 물을 수 있다
    if ('Notification' in window && Notification.permission === 'default') {
      void Notification.requestPermission();
    }
    createJob([...selected], {
      onSuccess: () => {
        // 다른 페이지에 가 있어도 전역 워처가 폴링을 이어가 완료를 알린다
        useRevisionWatchStore.getState().watch({ projectId, meetingId });
        onDone();
      },
    });
  };

  if (isLoading) {
    return (
      <div className="border-border flex justify-center rounded-md border py-10">
        <Loader label="갱신할 문서를 고르는 중..." />
      </div>
    );
  }

  if (isError) {
    return (
      <div className="border-border flex flex-col items-center gap-3 rounded-md border py-8">
        <p className="text-error text-sm">{revisionErrorMessage(error)}</p>
        <Button variant="secondary" size="sm" onClick={onDone}>
          닫기
        </Button>
      </div>
    );
  }

  if (!recommendations || recommendations.length === 0) {
    return (
      <div className="border-border flex flex-col items-center gap-3 rounded-md border py-8">
        <p className="text-text-secondary text-sm">이번 회의로 갱신할 만한 문서가 없어요.</p>
        <Button variant="secondary" size="sm" onClick={onDone}>
          닫기
        </Button>
      </div>
    );
  }

  return (
    <div className="border-border rounded-md border p-4">
      <p className="text-text-secondary mb-3 text-sm">
        회의록을 근거로 AI 가 고칠 문서를 추천했어요. 갱신할 문서를 고르세요.
      </p>
      <ul className="flex flex-col gap-1">
        {recommendations.map((recommendation) => (
          <li key={recommendation.documentId}>
            <label className="hover:bg-msg-hover flex cursor-pointer items-center gap-3 rounded-md px-2 py-2">
              <input
                type="checkbox"
                checked={selected.has(recommendation.documentId)}
                onChange={() => toggle(recommendation.documentId)}
                className="accent-btn-primary h-4 w-4"
              />
              <span className="text-text-primary min-w-0 flex-1 truncate text-sm">
                {recommendation.title}
              </span>
              <span className="bg-bg-tertiary text-text-secondary shrink-0 rounded-full px-2 py-0.5 text-xs">
                {DOCUMENT_CATEGORY_LABELS[recommendation.category] ?? recommendation.category}
              </span>
            </label>
          </li>
        ))}
      </ul>
      <div className="mt-4 flex items-center justify-between gap-4">
        <p className="text-text-muted text-xs">문서당 1~2분 정도 걸려요.</p>
        <div className="flex shrink-0 gap-2">
          <Button variant="outline" size="sm" onClick={onDone}>
            취소
          </Button>
          <Button size="sm" isLoading={isPending} disabled={selected.size === 0} onClick={submit}>
            갱신 요청{selected.size > 0 ? ` (${selected.size})` : ''}
          </Button>
        </div>
      </div>
    </div>
  );
}

/**
 * 문서 갱신 탭 — 추천받기 → 진행 폴링 → diff 검토(적용/거절)까지 이 안에서 끝난다.
 * 상단 요약은 이 회의(의 최신 갱신 잡)로 반영된 문서를 보여준다.
 * ponytail: 폴링 API 가 최신 잡만 주므로, 새 잡을 만들면 이전 잡의 반영 기록은 화면에서
 * 사라진다 — 잡 이력 조회가 필요해지면 백엔드 API 부터 늘려야 한다.
 */
export function RevisionTab({ projectId, meetingId }: { projectId: string; meetingId: string }) {
  const { data: minutes } = useMinutes(meetingId);
  const { data: suggestions = [], isLoading } = useRevisionSuggestions(projectId, meetingId);
  const applyMutation = useApplySuggestion(projectId, meetingId);
  const rejectMutation = useRejectSuggestion(projectId, meetingId);

  const [openDiffId, setOpenDiffId] = useState<number | null>(null);
  // 추천 라운드가 캐시에 살아 있으면(고르다 나갔다 온 경우) 피커를 다시 연 채로 시작한다
  const queryClient = useQueryClient();
  const [selecting, setSelecting] = useState(
    () =>
      queryClient.getQueryData(REVISION_RECOMMENDATIONS_QUERY_KEY(meetingId, projectId)) !==
      undefined,
  );

  // 라운드 종료(갱신 요청·취소) — 캐시를 지워 다음 방문에 피커가 다시 열리지 않게 한다.
  // 제거는 피커가 내려간 다음 틱에: 관찰자가 붙은 채 지우면 빈 캐시로 재조회가 돌 수 있다.
  const closePicker = () => {
    setSelecting(false);
    setTimeout(
      () =>
        queryClient.removeQueries({
          queryKey: REVISION_RECOMMENDATIONS_QUERY_KEY(meetingId, projectId),
        }),
      0,
    );
  };

  const inProgress = suggestions.filter(
    (s) => s.status === 'PENDING' || s.status === 'PROCESSING',
  );
  const applied = suggestions.filter((s) => s.status === 'APPLIED');
  // 진행 중인 잡이 있으면 서버가 새 잡을 409 로 거절한다 — 버튼도 같은 기준으로 잠근다
  const canStart = inProgress.length === 0;

  const isActing = (suggestion: RevisionSuggestion, mutation: typeof applyMutation) =>
    mutation.isPending && mutation.variables?.suggestionId === suggestion.suggestionId;

  if (!minutes) {
    return (
      <p className="text-text-secondary py-10 text-center text-sm">
        회의록을 먼저 생성하면, 그 내용을 근거로 기존 문서를 갱신할 수 있어요.
      </p>
    );
  }

  if (isLoading) {
    return (
      <div className="flex justify-center py-10">
        <Loader label="갱신 상태를 확인하는 중..." />
      </div>
    );
  }

  return (
    <section className="flex flex-col gap-5">
      {applied.length > 0 && (
        <div className="bg-success/10 rounded-lg px-4 py-3">
          <p className="text-success mb-1.5 text-xs font-semibold">이 회의로 갱신된 문서</p>
          <ul className="flex flex-wrap gap-x-4 gap-y-1">
            {applied.map((suggestion) => (
              <li key={suggestion.suggestionId}>
                <Link
                  href={`/projects/${projectId}/documents/${suggestion.documentId}`}
                  className="text-text-primary text-sm underline underline-offset-2"
                >
                  {suggestion.documentTitle}
                </Link>
              </li>
            ))}
          </ul>
        </div>
      )}

      {selecting ? (
        <RecommendationPicker projectId={projectId} meetingId={meetingId} onDone={closePicker} />
      ) : (
        <div className="flex items-center justify-between gap-4">
          {inProgress.length > 0 ? (
            <span className="text-text-secondary flex items-center gap-1.5 text-sm">
              <Loader size={14} /> {inProgress.length}개 문서를 고치는 중 (문서당 1~2분)
            </span>
          ) : (
            <p className="text-text-secondary text-sm">
              {suggestions.length === 0
                ? '회의록을 근거로 AI 가 기존 문서의 수정안을 만들어 줘요.'
                : '완료된 제안의 변경 내용을 확인하고 적용하거나 거절하세요.'}
            </p>
          )}
          <Button
            size="sm"
            className="flex shrink-0 gap-1.5"
            disabled={!canStart}
            onClick={() => setSelecting(true)}
          >
            <FilePen size={14} /> {suggestions.length === 0 ? '갱신 문서 추천받기' : '다시 추천받기'}
          </Button>
        </div>
      )}

      {suggestions.length > 0 && (
        <ul className="flex flex-col gap-2">
          {suggestions.map((suggestion) => {
            const badge = STATUS_BADGE[suggestion.status];
            const diffOpen = openDiffId === suggestion.suggestionId;
            const reviewable =
              suggestion.status === 'COMPLETED' &&
              suggestion.originalContent !== null &&
              suggestion.suggestedContent !== null;

            return (
              <li key={suggestion.suggestionId} className="border-border rounded-md border">
                <div className="flex items-center gap-3 px-4 py-3">
                  {reviewable ? (
                    <button
                      type="button"
                      onClick={() => setOpenDiffId(diffOpen ? null : suggestion.suggestionId)}
                      aria-expanded={diffOpen}
                      className="text-text-primary hover:text-text-secondary flex min-w-0 flex-1 items-center gap-2 text-left text-sm font-medium"
                    >
                      {diffOpen ? (
                        <ChevronDown size={14} className="shrink-0" />
                      ) : (
                        <ChevronRight size={14} className="shrink-0" />
                      )}
                      <span className="truncate">{suggestion.documentTitle}</span>
                    </button>
                  ) : (
                    <span className="text-text-primary min-w-0 flex-1 truncate text-sm font-medium">
                      {suggestion.documentTitle}
                    </span>
                  )}
                  <Badge variant={badge.variant}>{badge.label}</Badge>
                  {(suggestion.status === 'PENDING' || suggestion.status === 'PROCESSING') && (
                    <Loader size={14} />
                  )}
                  {reviewable && (
                    <div className="flex shrink-0 gap-2">
                      <Button
                        variant="secondary"
                        size="sm"
                        isLoading={isActing(suggestion, rejectMutation)}
                        onClick={() => rejectMutation.mutate(suggestion)}
                      >
                        거절
                      </Button>
                      <Button
                        size="sm"
                        isLoading={isActing(suggestion, applyMutation)}
                        onClick={() => applyMutation.mutate(suggestion)}
                      >
                        적용
                      </Button>
                    </div>
                  )}
                </div>

                {suggestion.status === 'FAILED' && suggestion.failureReason && (
                  <p className="text-error border-border border-t px-4 py-2 text-xs">
                    {suggestion.failureReason}
                  </p>
                )}

                {diffOpen && reviewable && (
                  <div className="border-border border-t p-3">
                    <DiffView
                      before={suggestion.originalContent as string}
                      after={suggestion.suggestedContent as string}
                    />
                  </div>
                )}
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
