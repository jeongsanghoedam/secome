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

export interface RegenerateButtonInput {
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
 * 문구가 "다시 요약"이 아니라 "지금 만들기"인 이유: 이 상태를 쓰는 자리가 **항목이 한 건도
 * 없는 빈 화면** 하나뿐이다. 부르는 API 이름은 서버 계약대로 regenerate 로 남지만, 사용자
 * 눈에는 다시 만드는 일이 아니라 처음 만드는 일이다.
 */
export function regenerateButtonState({
  requesting,
  status,
  failureReason,
}: RegenerateButtonInput): RegenerateButtonState {
  if (requesting || isRegenerationRunning(status)) {
    return {
      label: '만드는 중',
      busy: true,
      // 70초쯤 걸리는 작업이다 — 얼마나 기다려야 하는지 말해 주지 않으면 멈춘 화면으로 읽힌다
      note: { text: '회의록을 읽어 정리하고 있어요. 1분 남짓 걸립니다.', tone: 'info' },
    };
  }

  if (status === 'FAILED') {
    return {
      label: '다시 시도',
      busy: false,
      note: { text: failureReason || '타임라인을 만들지 못했어요.', tone: 'error' },
    };
  }

  // 아직 누르지 않았거나(undefined), 끝난 결과를 목록에 이미 반영했다(COMPLETED)
  return { label: '지금 만들기', busy: false, note: null };
}
