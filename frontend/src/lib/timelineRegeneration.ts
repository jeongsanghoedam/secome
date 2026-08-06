import type { TimelineRegenerationStatus } from '@/hooks/useTimelineRegeneration';

/** 서버가 아직 일하고 있는 상태 — 이 동안만 잡을 다시 물어본다 */
export function isRegenerationRunning(status: TimelineRegenerationStatus | undefined): boolean {
  return status === 'PENDING' || status === 'PROCESSING';
}

/** 버튼 밑에 붙는 한 줄. 진행 중이라는 사실과 실패 이유는 버튼 문구에 담기지 않는다 */
export interface RegenerationNote {
  text: string;
  tone: 'info' | 'error';
}

export interface RegenerateButtonState {
  label: string;
  /** 진행 중 — `Button` 의 `isLoading` 이 스피너와 비활성을 함께 맡는다 */
  busy: boolean;
  note: RegenerationNote | null;
}

/**
 * 같은 API 를 부르는 두 자리 — 사용자 눈에는 다른 일이다.
 *
 * - `create` — 빈 화면. 그 구간에 요약이 **아직 없다.**
 * - `recreate` — 이번 주 상세. 이미 있는 요약을 새 회의록으로 **다시 만든다.**
 *
 * 부르는 API 는 둘 다 regenerate 다(서버 계약). 그 API 가 기존 항목을 요구하지 않고
 * 없으면 새로 만들어 주기 때문인데, 그 사정을 문구까지 끌고 오면 아직 아무것도 없는
 * 화면이 "다시 요약"이라고 말하게 된다.
 */
export type TimelineGenerationMode = 'create' | 'recreate';

export const GENERATION_COPY: Record<
  TimelineGenerationMode,
  { idle: string; busy: string; busyNote: string; done: string }
> = {
  create: {
    idle: '지금 만들기',
    busy: '만드는 중',
    busyNote: '회의록을 읽어 정리하고 있어요. 1분 남짓 걸립니다.',
    done: '타임라인을 만들었습니다.',
  },
  recreate: {
    idle: '다시 요약',
    busy: '요약하는 중',
    busyNote: '회의록을 다시 읽어 요약하고 있어요. 1분 남짓 걸립니다.',
    done: '이 구간을 다시 요약했습니다.',
  },
};

export interface RegenerateButtonInput {
  mode: TimelineGenerationMode;
  /** 요청(POST)이 나갔고 아직 jobId 를 못 받았다 */
  requesting: boolean;
  status?: TimelineRegenerationStatus;
  /** `FAILED` 일 때 서버가 준 이유. 사람이 읽으라고 온 문장이라 그대로 내보낸다 */
  failureReason?: string | null;
}

/**
 * 생성 버튼의 문구·진행 여부·안내 줄.
 *
 * 요청(뮤테이션)과 잡 상태(폴링)를 **한자리에서** 읽는 이유는, 둘이 이어 달리는 하나의
 * 작업이어서다. 화면이 조건을 나눠 세면 요청은 끝났는데 첫 폴링 응답은 아직 안 온
 * 한 틱이 "아무 일도 안 하는" 상태로 새어 나간다.
 *
 * 남이 먼저 눌러 이미 도는 중인 경우를 따로 다루지 않는다 — 서버가 거절하지 않고 **도는 중인
 * jobId 를 그대로** 주므로, 화면에서는 내가 시작한 것과 구별할 필요도 방법도 없다.
 *
 * 갈리는 것은 문구뿐이고 상태를 읽는 규칙은 하나다 — 진행·실패·대기는 두 자리에서 똑같이
 * 굴러야 해서, 모드로 나누는 대신 문구표만 갈아끼운다.
 */
export function regenerateButtonState({
  mode,
  requesting,
  status,
  failureReason,
}: RegenerateButtonInput): RegenerateButtonState {
  const copy = GENERATION_COPY[mode];

  if (requesting || isRegenerationRunning(status)) {
    return {
      label: copy.busy,
      busy: true,
      // 70초쯤 걸리는 작업이다 — 얼마나 기다려야 하는지 말해 주지 않으면 멈춘 화면으로 읽힌다
      note: { text: copy.busyNote, tone: 'info' },
    };
  }

  if (status === 'FAILED') {
    return {
      label: '다시 시도',
      busy: false,
      note: { text: failureReason || '요약을 만들지 못했어요.', tone: 'error' },
    };
  }

  // 아직 누르지 않았거나(undefined), 끝난 결과를 목록에 이미 반영했다(COMPLETED)
  return { label: copy.idle, busy: false, note: null };
}
