'use client';

import { useEffect, useRef, useState } from 'react';

import { Badge, Button, Dialog, dialog, Loader, toast } from '@/components/common';
import {
  InterviewAnswerInput,
  setupErrorMessage,
  TemplateRecommendation,
  useAppendInterviewAnswers,
  useCreateAiDraft,
  useInterviewQuestionRecommendations,
  useTemplateRecommendations,
} from '@/hooks/useProjectSetup';

type Step = 'intro' | 'interview' | 'template' | 'generate';
type GenerateStatus = 'pending' | 'creating' | 'done' | 'failed';
interface TemplateItem extends TemplateRecommendation {
  source: 'recommended' | 'additional' | 'custom';
}
interface DraftItem {
  title: string;
  description?: string;
}

function IntroStep({ onStart, onSkip }: { onStart: () => void; onSkip: () => void }) {
  return (
    <>
      <Dialog.Header>초기 문서를 만들어 드릴까요?</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-2">
        <p className="text-text-secondary text-sm">
          방금 입력한 프로젝트 정보를 바탕으로, AI 가 이 프로젝트에 필요한 서류의 초안을 만들어
          드려요.
        </p>
        <p className="text-text-muted text-xs">
          지금 하지 않아도 괜찮아요 — 문서 페이지에서 언제든 다시 시작할 수 있어요.
        </p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={onSkip}>
          나중에 하기
        </Button>
        <Button onClick={onStart}>시작하기</Button>
      </Dialog.Footer>
    </>
  );
}

/** 추가 조사(후속 인터뷰) — 선택 단계. 리더만 진입한다(문답 저장이 리더 전용이라). */
function InterviewStep({
  projectId,
  onSkip,
  onDone,
}: {
  projectId: string;
  onSkip: () => void;
  onDone: () => void;
}) {
  const {
    mutate: recommend,
    data: recommendation,
    isPending: isRecommending,
    isError,
    error,
  } = useInterviewQuestionRecommendations(projectId);
  const { mutate: append, isPending: isSaving } = useAppendInterviewAnswers(projectId);
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const startedRef = useRef(false);

  useEffect(() => {
    if (startedRef.current) return;
    startedRef.current = true;
    recommend();
  }, [recommend]);

  const questions = recommendation?.questions ?? [];

  const submit = (after: 'more' | 'continue') => {
    const interviewAnswers: InterviewAnswerInput[] = questions.map((q) => ({
      questionText: q,
      answerText: answers[q]?.trim() || null,
    }));
    append(interviewAnswers, {
      onSuccess: () => {
        setAnswers({});
        if (after === 'more') recommend();
        else onDone();
      },
      onError: (err) => toast.error(setupErrorMessage(err)),
    });
  };

  if (isRecommending) {
    return (
      <>
        <Dialog.Header>추가로 궁금한 것을 물어볼게요</Dialog.Header>
        <Dialog.Body>
          <div className="flex justify-center py-10">
            <Loader label="질문을 만드는 중..." />
          </div>
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={onSkip}>
            건너뛰기
          </Button>
        </Dialog.Footer>
      </>
    );
  }

  if (isError) {
    return (
      <>
        <Dialog.Header>추가로 궁금한 것을 물어볼게요</Dialog.Header>
        <Dialog.Body>
          <p className="text-error py-6 text-center text-sm">{setupErrorMessage(error)}</p>
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={onSkip}>
            건너뛰기
          </Button>
          <Button onClick={() => recommend()}>다시 시도</Button>
        </Dialog.Footer>
      </>
    );
  }

  if (questions.length === 0) {
    return (
      <>
        <Dialog.Header>추가로 궁금한 것을 물어볼게요</Dialog.Header>
        <Dialog.Body>
          <p className="text-text-secondary py-6 text-center text-sm">
            더 물어볼 내용이 없어요. 바로 서류 추천으로 진행할게요.
          </p>
        </Dialog.Body>
        <Dialog.Footer>
          <Button onClick={onDone}>서류 추천으로 진행</Button>
        </Dialog.Footer>
      </>
    );
  }

  return (
    <>
      <Dialog.Header>추가로 궁금한 것을 물어볼게요</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-3">
        <p className="text-text-secondary text-sm">
          답하지 않아도 괜찮아요. 답할수록 서류 추천·초안 품질이 좋아져요. (
          {recommendation?.totalCount}/{recommendation?.maxCount})
        </p>
        {questions.map((q) => (
          <div key={q} className="flex flex-col gap-1">
            <label className="text-text-primary text-sm font-medium">{q}</label>
            <textarea
              value={answers[q] ?? ''}
              onChange={(e) => setAnswers((prev) => ({ ...prev, [q]: e.target.value }))}
              maxLength={1000}
              placeholder="건너뛰려면 비워두세요"
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted min-h-16 rounded-sm border px-3 py-2 text-sm focus:outline-none"
            />
          </div>
        ))}
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={onSkip}>
          건너뛰기
        </Button>
        <Button variant="secondary" isLoading={isSaving} onClick={() => submit('more')}>
          저장하고 더 질문받기
        </Button>
        <Button isLoading={isSaving} onClick={() => submit('continue')}>
          저장하고 계속
        </Button>
      </Dialog.Footer>
    </>
  );
}

/** 문서 템플릿 선택 — 추천을 받아 무엇을 어떻게 만들지 고르고 취소도 여기서 한다. */
function TemplateStep({
  projectId,
  onCancel,
  onSubmit,
}: {
  projectId: string;
  onCancel: () => void;
  onSubmit: (items: DraftItem[]) => void;
}) {
  const { mutate: recommend, data, isPending, isError, error } = useTemplateRecommendations(projectId);
  const startedRef = useRef(false);
  const [items, setItems] = useState<TemplateItem[]>([]);
  const [selected, setSelected] = useState<Set<number>>(new Set());
  const [customTitle, setCustomTitle] = useState('');
  const [customDescription, setCustomDescription] = useState('');

  useEffect(() => {
    if (startedRef.current) return;
    startedRef.current = true;
    recommend();
  }, [recommend]);

  useEffect(() => {
    if (!data) return;
    setItems([
      ...data.recommendedTemplates.map((t) => ({ ...t, source: 'recommended' as const })),
      ...data.additionalTemplates.map((t) => ({ ...t, source: 'additional' as const })),
    ]);
    // 꼭 필요한 서류(recommendedTemplates)만 기본 체크 — 이 배열이 앞쪽 인덱스를 차지한다
    setSelected(new Set(data.recommendedTemplates.map((_, i) => i)));
  }, [data]);

  const addCustom = () => {
    const title = customTitle.trim();
    if (!title) return;
    if (items.some((it) => it.title === title)) {
      toast.error('이미 목록에 있는 제목이에요.');
      return;
    }
    const description = customDescription.trim();
    setSelected((prev) => new Set(prev).add(items.length));
    setItems((prev) => [...prev, { title, description, source: 'custom' as const }]);
    setCustomTitle('');
    setCustomDescription('');
  };

  const toggle = (index: number) =>
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(index)) next.delete(index);
      else next.add(index);
      return next;
    });

  if (isPending) {
    return (
      <>
        <Dialog.Header>어떤 서류가 필요한지 살펴볼게요</Dialog.Header>
        <Dialog.Body>
          <div className="flex flex-col items-center gap-2 py-10">
            <Loader label="AI 가 서류를 고르는 중..." />
            <p className="text-text-muted text-xs">최대 1분 정도 걸려요.</p>
          </div>
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={onCancel}>
            취소
          </Button>
        </Dialog.Footer>
      </>
    );
  }

  if (isError) {
    return (
      <>
        <Dialog.Header>어떤 서류가 필요한지 살펴볼게요</Dialog.Header>
        <Dialog.Body>
          <p className="text-error py-6 text-center text-sm">{setupErrorMessage(error)}</p>
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={onCancel}>
            취소
          </Button>
          <Button onClick={() => recommend()}>다시 시도</Button>
        </Dialog.Footer>
      </>
    );
  }

  return (
    <>
      <Dialog.Header>어떤 서류가 필요한지 살펴볼게요</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-4">
        {items.length === 0 ? (
          <p className="text-text-secondary text-sm">
            추천할 서류가 없어요. 아래에서 직접 추가해 보세요.
          </p>
        ) : (
          <ul className="flex flex-col gap-1">
            {items.map((item, i) => (
              <li key={item.source + item.title}>
                <label className="hover:bg-msg-hover flex cursor-pointer items-start gap-3 rounded-md px-2 py-2">
                  <input
                    type="checkbox"
                    checked={selected.has(i)}
                    onChange={() => toggle(i)}
                    className="accent-btn-primary mt-0.5 h-4 w-4 shrink-0"
                  />
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      <span className="text-text-primary text-sm font-medium">{item.title}</span>
                      {item.source === 'recommended' && <Badge variant="warning">꼭 필요</Badge>}
                      {item.source === 'custom' && <Badge variant="outline">직접 입력</Badge>}
                    </div>
                    {item.description && (
                      <p className="text-text-secondary text-xs">{item.description}</p>
                    )}
                  </div>
                </label>
              </li>
            ))}
          </ul>
        )}

        <div className="border-border flex flex-col gap-2 rounded-md border p-3">
          <p className="text-text-secondary text-xs">목록에 없는 서류를 직접 추가하세요.</p>
          <div className="flex gap-2">
            <input
              value={customTitle}
              onChange={(e) => setCustomTitle(e.target.value)}
              placeholder="서류 제목"
              maxLength={300}
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted flex-1 rounded-sm border px-3 py-2 text-sm focus:outline-none"
            />
            <Button type="button" variant="secondary" onClick={addCustom}>
              추가
            </Button>
          </div>
          <input
            value={customDescription}
            onChange={(e) => setCustomDescription(e.target.value)}
            placeholder="한 줄 설명 (선택)"
            maxLength={300}
            className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted rounded-sm border px-3 py-2 text-sm focus:outline-none"
          />
        </div>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={onCancel}>
          취소
        </Button>
        <Button
          disabled={selected.size === 0}
          onClick={() =>
            onSubmit(
              [...selected]
                .sort((a, b) => a - b)
                .map((i) => ({
                  title: items[i].title,
                  description: items[i].description || undefined,
                })),
            )
          }
        >
          선택한 문서 생성{selected.size > 0 ? ` (${selected.size})` : ''}
        </Button>
      </Dialog.Footer>
    </>
  );
}

const GENERATE_CONCURRENCY = 5;

/** 실제 생성 — 동시 5건 풀로 돈다. 다이얼로그를 닫아도 요청은 계속 진행돼 문서가 만들어진다. */
function GenerateStep({
  projectId,
  items,
  onClose,
}: {
  projectId: string;
  items: DraftItem[];
  onClose: () => void;
}) {
  const { mutateAsync: createDraft } = useCreateAiDraft(projectId);
  const [statuses, setStatuses] = useState<GenerateStatus[]>(() => items.map(() => 'pending'));
  const [savedTitles, setSavedTitles] = useState<string[]>(() => items.map((it) => it.title));
  const startedRef = useRef(false);
  // siblingTitles 는 이번 배치 전체 제목 — 자기 자신 포함해도 서버가 제외한다
  const siblingTitles = items.map((it) => it.title);

  const runItem = async (index: number) => {
    setStatuses((prev) => prev.map((s, i) => (i === index ? 'creating' : s)));
    try {
      const doc = await createDraft({
        title: items[index].title,
        description: items[index].description,
        siblingTitles,
      });
      setSavedTitles((prev) => prev.map((t, i) => (i === index ? doc.title : t)));
      setStatuses((prev) => prev.map((s, i) => (i === index ? 'done' : s)));
    } catch {
      setStatuses((prev) => prev.map((s, i) => (i === index ? 'failed' : s)));
    }
  };

  useEffect(() => {
    if (startedRef.current) return;
    startedRef.current = true;
    let next = 0;
    const worker = async () => {
      while (next < items.length) {
        const i = next;
        next += 1;
        await runItem(i);
      }
    };
    void Promise.all(
      Array.from({ length: Math.min(GENERATE_CONCURRENCY, items.length) }, worker),
    );
    // 마운트 시 한 번만 — items/runItem 은 이 배치 동안 바뀌지 않는다
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const allSettled = statuses.every((s) => s === 'done' || s === 'failed');
  const doneCount = statuses.filter((s) => s === 'done').length;
  const failedCount = statuses.filter((s) => s === 'failed').length;

  return (
    <>
      <Dialog.Header>문서를 생성하고 있어요</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-3">
        <p className="text-text-secondary text-sm">
          {allSettled
            ? `${doneCount}건 완료${failedCount > 0 ? ` · ${failedCount}건 실패` : ''}`
            : `문서당 수십 초~수 분 걸려요 (${doneCount}/${items.length} 완료)`}
        </p>
        <ul className="flex flex-col gap-1">
          {items.map((item, i) => (
            <li
              key={item.title + i}
              className="border-border flex items-center gap-3 rounded-md border px-3 py-2"
            >
              <span className="text-text-primary min-w-0 flex-1 truncate text-sm">
                {savedTitles[i]}
              </span>
              {statuses[i] === 'pending' && (
                <span className="text-text-muted text-xs">대기 중</span>
              )}
              {statuses[i] === 'creating' && <Loader size={14} />}
              {statuses[i] === 'done' && <Badge variant="success">완료</Badge>}
              {statuses[i] === 'failed' && (
                <>
                  <Badge variant="error">실패</Badge>
                  <Button size="sm" variant="secondary" onClick={() => runItem(i)}>
                    재시도
                  </Button>
                </>
              )}
            </li>
          ))}
        </ul>
        {!allSettled && (
          <p className="text-text-muted text-xs">
            닫아도 생성은 계속돼요 — 완료되면 문서 목록에 나타나요.
          </p>
        )}
      </Dialog.Body>
      <Dialog.Footer>
        <Button disabled={!allSettled} onClick={onClose}>
          {allSettled ? '완료' : '생성 중...'}
        </Button>
      </Dialog.Footer>
    </>
  );
}

/**
 * 프로젝트 인터뷰를 근거로 초기 문서를 만드는 위저드.
 * 대시보드에서 프로젝트 생성 직후 1회 자동으로 열리거나(showIntro),
 * 문서 페이지가 비어 있을 때 언제든 다시 열 수 있다.
 */
export function InitialDocsDialog({
  projectId,
  isLeader,
  showIntro = false,
}: {
  projectId: string;
  isLeader: boolean;
  showIntro?: boolean;
}) {
  const [step, setStep] = useState<Step>(
    showIntro ? 'intro' : isLeader ? 'interview' : 'template',
  );
  const [draftItems, setDraftItems] = useState<DraftItem[]>([]);

  const goToTemplate = () => setStep('template');

  return (
    <Dialog>
      {step === 'intro' && (
        <IntroStep
          onStart={() => setStep(isLeader ? 'interview' : 'template')}
          onSkip={() => dialog.close()}
        />
      )}
      {step === 'interview' && (
        <InterviewStep projectId={projectId} onSkip={goToTemplate} onDone={goToTemplate} />
      )}
      {step === 'template' && (
        <TemplateStep
          projectId={projectId}
          onCancel={() => dialog.close()}
          onSubmit={(selectedItems) => {
            setDraftItems(selectedItems);
            setStep('generate');
          }}
        />
      )}
      {step === 'generate' && (
        <GenerateStep projectId={projectId} items={draftItems} onClose={() => dialog.close()} />
      )}
    </Dialog>
  );
}
