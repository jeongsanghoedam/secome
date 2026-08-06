import { http, HttpResponse } from 'msw';

import { kstWeekStart } from '@/lib/timeline';

/**
 * 프로젝트 타임라인 Mock API. 백엔드가 아직 안 붙은 동안에도 화면을 볼 수 있어야 한다 —
 * 과거 3주(ACTUAL) + 미래 2주(FORECAST)를 **오늘 기준으로** 만들어, 언제 열어도
 * 가운데가 이번 주가 되게 한다.
 *
 * 화면이 다뤄야 하는 까다로운 경우를 일부러 심어 뒀다:
 * - 결정 12건인 주 → '외 N건' 접기
 * - verdict 세 값이 모두 있는 채점 목록 → NOT_MENTIONED 가 실패로 보이지 않는지
 * - 이번 주에 남아 있는 지난주의 FORECAST → ACTUAL 이 이기는지(중복 제거)
 * - 회의록 1건인 주와 2건인 주 → 한 줄 표현과 목록 표현이 둘 다 보이는지
 * - changedDocs 에 있는데 links.documents 에 없는 제목 → 링크 없이 평문으로 남는지
 * - 회의는 했지만 회의록이 없는 주(links.meetings 빈 배열) → 근거 줄이 아예 안 뜨는지
 * - 3주 전 구간의 재생성은 늘 실패한다 → failureReason 이 그대로 보이는지
 */
const week = (offset: number) => kstWeekStart(Date.now(), offset);

/** 그 구간이 끝난 다음 월요일 새벽에 배치가 돈다는 가정 */
const generatedAfter = (periodStart: string) =>
  new Date(Date.parse(`${periodStart}T00:00:00Z`) + 7 * 86_400_000).toISOString();

const CURRENT = {
  periodStart: week(0),
  kind: 'ACTUAL',
  headline: '반품 30일·검수 후 환불 확정',
  meetingCount: 1,
  decisionCount: 8,
  appliedRevisionCount: 4,
  openIssueCount: 4,
  resolvedCount: 0,
  generatedAt: generatedAfter(week(0)),
  body: {
    headline: '반품 30일·검수 후 환불 확정',
    decisions: [
      { statement: '반품 기한 30일로 확대', rationale: '브랜드 요구·설문 결과' },
      { statement: '환불은 검수 완료 후 집행', rationale: '허위 반품 손실 방지' },
      { statement: '왕복 배송비는 귀책 사유로 나눈다', rationale: '고객센터 분쟁 사례' },
      { statement: '단순 변심 반품은 포인트 환급 선택 가능', rationale: '재구매 유도' },
      { statement: '검수 기준표를 상품군별로 만든다', rationale: '상담사 판단 편차' },
      { statement: '반품 접수는 앱에서만 받는다', rationale: '전화 접수 이력 누락' },
      { statement: '브랜드별 예외 조항은 두지 않는다', rationale: '정책 일관성' },
      { statement: '정책 시행일은 다음 달 1일', rationale: '공지 유예 2주 확보' },
    ],
    changedDocs: [
      { title: '쇼핑몰 요구사항 명세서', summary: 'R2Q3 30일로 수정' },
      { title: '반품·환불 정책', summary: '검수 절차와 귀책 판정 기준 추가' },
      { title: '고객센터 응대 스크립트', summary: '변심 반품 안내 문구 교체' },
      { title: 'API 명세 - 주문', summary: '반품 상태값 INSPECTING 추가' },
    ],
    openIssues: [
      { statement: '브랜드 3곳 재공지 담당 지정', reason: '담당 미정' },
      { statement: '검수 기준표 작성 일정', reason: '상품팀 리소스 확인 중' },
      { statement: '포인트 환급 회계 처리 방식', reason: '재무 검토 대기' },
      { statement: '기존 주문 소급 적용 여부', reason: '법무 자문 회신 전' },
    ],
    resolved: [],
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '브랜드 재공지 담당을 정한다',
        reason: '보류 안건',
        confidence: 'HIGH',
      },
      {
        horizon: 'NEXT',
        statement: '검수 기준표 초안을 공유한다',
        reason: '정책 시행일 역산',
        confidence: 'LOW',
      },
    ],
    forecastReview: [
      {
        statement: '반품 기한을 확정한다',
        verdict: 'DONE',
        evidence: '요구사항 명세서 R2Q3 반영',
      },
      {
        statement: '배송비 부담 주체를 정리한다',
        verdict: 'NOT_DONE',
        evidence: '시간 부족으로 다음 회의로 넘김',
      },
      {
        statement: '반품 통계 대시보드를 검토한다',
        verdict: 'NOT_MENTIONED',
        evidence: '회의록에 관련 언급이 없다',
      },
    ],
  },
  links: {
    meetings: [{ id: 15, title: '3차 회의 (운영 정책 변경 및 관련 문서 갱신)' }],
    // 'API 명세 - 주문' 은 일부러 뺐다 — changedDocs 에는 있는데 여기 없는 제목이
    // 화면에서 어떻게 보이는지(링크 없이 평문) 확인하기 위한 자리다
    documents: [
      { id: '3f2a1c9e-6b7d-4c2f-9a11-0e5d8b3c7a44', title: '쇼핑몰 요구사항 명세서' },
      { id: '8c41d2b0-5e93-4a17-b6d8-2f7c9e1a5b30', title: '반품·환불 정책' },
      { id: 'b0e7a934-1c58-42df-9e26-7a3d5f8c0b12', title: '고객센터 응대 스크립트' },
    ],
  },
};

/**
 * 지난주에 "이번 주"를 예측해 둔 것이 그대로 남아 있는 경우.
 * 같은 periodStart 에 ACTUAL 이 있으므로 화면에는 나오면 안 된다.
 */
const CURRENT_STALE_FORECAST = {
  periodStart: week(0),
  kind: 'FORECAST',
  headline: '반품 정책 마무리 예상',
  meetingCount: 0,
  decisionCount: 0,
  appliedRevisionCount: 0,
  openIssueCount: 0,
  resolvedCount: 0,
  generatedAt: generatedAfter(week(-1)),
  body: {
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '반품 기한을 확정한다',
        reason: '지난주 보류 안건',
        confidence: 'HIGH',
      },
      {
        horizon: 'NEXT',
        statement: '배송비 부담 주체를 정리한다',
        reason: '정책 문서 공백',
        confidence: 'LOW',
      },
    ],
  },
  // 아직 일어나지 않은 일이라 근거가 없다 — FORECAST 는 언제나 null 이다
  links: null,
};

const LAST_WEEK = {
  periodStart: week(-1),
  kind: 'ACTUAL',
  headline: 'MVP 스코프·R&R·마일스톤 확정',
  meetingCount: 2,
  decisionCount: 12,
  appliedRevisionCount: 3,
  openIssueCount: 2,
  resolvedCount: 2,
  generatedAt: generatedAfter(week(-1)),
  body: {
    headline: 'MVP 스코프·R&R·마일스톤 확정',
    // 12건 — 중요한 순서로 온다. 화면은 앞 3건만 펼치고 나머지는 '외 9건' 으로 접는다.
    decisions: [
      { statement: 'MVP 범위는 주문·결제·반품 셋으로 자른다', rationale: '8주 일정' },
      { statement: '결제는 PG 한 곳만 붙인다', rationale: '검수 기간 단축' },
      { statement: '추천 기능은 MVP 이후로 미룬다', rationale: '데이터 부족' },
      { statement: '프론트는 Next.js, 백엔드는 Spring Boot', rationale: '팀 숙련도' },
      { statement: '배포는 주 1회 목요일', rationale: '주말 장애 대응 회피' },
      { statement: '디자인 시스템은 기존 토큰을 재사용한다', rationale: '리소스 절감' },
      { statement: '테스트는 결제 경로만 E2E 로 덮는다', rationale: '위험 기반 우선순위' },
      { statement: '로그는 30일 보관', rationale: '비용·감사 요건 절충' },
      { statement: '관리자 화면은 최소 기능만', rationale: '내부 사용자 3명' },
      { statement: '모바일 웹 우선, 앱은 보류', rationale: '트래픽 비중 78%' },
      { statement: '알림은 이메일만 지원', rationale: '문자 비용' },
      { statement: '마일스톤 3개(스펙·구현·안정화)로 나눈다', rationale: '중간 점검 지점 확보' },
    ],
    changedDocs: [
      { title: 'MVP 스코프 문서', summary: '기능 목록과 제외 항목 확정' },
      { title: '팀 R&R', summary: '영역별 담당자 지정' },
      { title: '마일스톤 계획', summary: '3개 구간과 종료 조건 기술' },
    ],
    openIssues: [
      { statement: 'PG 계약 일정', reason: '견적 회신 대기' },
      { statement: '스테이징 서버 예산', reason: '승인 절차 진행 중' },
    ],
    resolved: [
      { statement: 'PRD 작성', evidence: '요구사항 명세서 반영' },
      { statement: '기술 스택 선정', evidence: '아키텍처 문서 1장 갱신' },
    ],
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '반품 정책 세부 조항을 정한다',
        reason: '스코프에 포함된 미정 영역',
        confidence: 'HIGH',
      },
    ],
    forecastReview: [
      {
        statement: '킥오프 액션 아이템을 문서로 옮긴다',
        verdict: 'DONE',
        evidence: 'R&R 문서 생성',
      },
      {
        statement: '경쟁사 조사를 공유한다',
        verdict: 'NOT_MENTIONED',
        evidence: '회의록에 관련 언급이 없다',
      },
    ],
  },
  links: {
    // 회의가 열린 순서 — 둘 이상이라 목록으로 보인다
    meetings: [
      { id: 12, title: '1차 스코프 정의 회의' },
      { id: 13, title: '2차 회의 (R&R·마일스톤 확정)' },
    ],
    documents: [
      { id: 'd41f6a72-9b03-4c85-8e17-6c2a9d4b1e58', title: 'MVP 스코프 문서' },
      { id: '5a9c3e18-7d42-4f6b-a093-1e8b7c2d5049', title: '팀 R&R' },
      { id: '7e2b845d-3c19-4a70-9f26-8d5a1b3c6e77', title: '마일스톤 계획' },
    ],
  },
};

const TWO_WEEKS_AGO = {
  periodStart: week(-2),
  kind: 'ACTUAL',
  headline: '킥오프 · 팀 규칙과 협업 도구 정리',
  meetingCount: 1,
  decisionCount: 5,
  appliedRevisionCount: 2,
  openIssueCount: 3,
  resolvedCount: 1,
  generatedAt: generatedAfter(week(-2)),
  body: {
    headline: '킥오프 · 팀 규칙과 협업 도구 정리',
    decisions: [
      { statement: '데일리 스크럼은 10시 15분', rationale: '전원 가능 시간대' },
      { statement: '회의는 30분을 기본으로 한다', rationale: '집중도' },
      { statement: '문서는 이 서비스 안에서만 관리한다', rationale: '흩어짐 방지' },
      { statement: '결정은 회의록에 한 줄로 남긴다', rationale: '나중에 근거를 찾기 위해' },
      { statement: '스프린트는 1주 단위', rationale: '짧은 피드백 주기' },
    ],
    changedDocs: [
      { title: '팀 그라운드 룰', summary: '회의·문서 규칙 신규 작성' },
      { title: '프로젝트 개요', summary: '목표와 성공 기준 추가' },
    ],
    openIssues: [
      { statement: '휴가 일정 공유 방법', reason: '도구 미정' },
      { statement: '코드 리뷰 SLA', reason: '합의 전' },
      { statement: '외부 디자이너 합류 시점', reason: '계약 검토 중' },
    ],
    resolved: [{ statement: '프로젝트 채널 개설', evidence: '전체 채팅방 생성' }],
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '킥오프 액션 아이템을 문서로 옮긴다',
        reason: '구두 합의만 있다',
        confidence: 'HIGH',
      },
      {
        horizon: 'NEXT',
        statement: '경쟁사 조사를 공유한다',
        reason: '스코프 판단에 필요',
        confidence: 'LOW',
      },
    ],
  },
  links: {
    // meetingCount 와 meetings 는 서버에서 같은 목록(회의록 있는 회의)에서 나오므로 길이가 늘
    // 같다. 어긋난 목을 두면 화면이 없는 상태를 대비하게 된다.
    meetings: [{ id: 9, title: '킥오프' }],
    documents: [
      { id: '2c8d5f31-4e07-4b92-8a65-9f1e3d7c0a26', title: '팀 그라운드 룰' },
      { id: '9b3e7c40-6a15-4d83-b721-4c8f2e9a5d13', title: '프로젝트 개요' },
    ],
  },
};

const NEXT_WEEK = {
  periodStart: week(1),
  kind: 'FORECAST',
  headline: '',
  meetingCount: 0,
  decisionCount: 0,
  appliedRevisionCount: 0,
  openIssueCount: 0,
  resolvedCount: 0,
  generatedAt: generatedAfter(week(0)),
  body: {
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '브랜드 3곳 재공지 담당을 지정한다',
        reason: '이번 주 보류 안건',
        confidence: 'HIGH',
      },
      {
        horizon: 'NEXT',
        statement: '검수 기준표 초안을 공유한다',
        reason: '정책 시행일에서 역산한 일정',
        confidence: 'HIGH',
      },
      {
        horizon: 'NEXT',
        statement: '포인트 환급 회계 처리를 확정한다',
        reason: '재무 검토가 끝나야 한다',
        confidence: 'LOW',
      },
    ],
  },
  links: null,
};

const IN_TWO_WEEKS = {
  periodStart: week(2),
  kind: 'FORECAST',
  headline: '',
  meetingCount: 0,
  decisionCount: 0,
  appliedRevisionCount: 0,
  openIssueCount: 0,
  resolvedCount: 0,
  generatedAt: generatedAfter(week(0)),
  body: {
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '기존 주문 소급 적용 여부를 결론 낸다',
        reason: '법무 자문 회신 예정',
        confidence: 'LOW',
      },
      {
        horizon: 'NEXT',
        statement: '반품 정책 공지문을 배포한다',
        reason: '시행일 2주 전 공지 규칙',
        confidence: 'LOW',
      },
    ],
  },
  links: null,
};

/**
 * 긴 머리말과 긴 근거가 있는 주. 목록 카드가 제목을 두 줄까지 펴는지, 상세 패널이 본문과
 * 근거를 줄을 나눠 끝까지 보여 주는지(좁은 화면에서도 근거를 숨기지 않는지) 확인하는 자리다.
 */
const THREE_WEEKS_AGO = {
  periodStart: week(-3),
  kind: 'ACTUAL',
  headline: '사전 조사 · 결제 대행사 비교와 개인정보 처리 범위 1차 정리, 외주 계약 조건 확인',
  meetingCount: 1,
  decisionCount: 2,
  appliedRevisionCount: 1,
  openIssueCount: 1,
  resolvedCount: 0,
  generatedAt: generatedAfter(week(-3)),
  body: {
    headline: '사전 조사 · 결제 대행사 비교와 개인정보 처리 범위 1차 정리, 외주 계약 조건 확인',
    decisions: [
      {
        statement: '결제 대행사는 수수료보다 정산 주기를 우선해 고른다',
        rationale:
          '초기 현금 흐름이 빠듯해 정산이 늦으면 재고 매입이 막힌다. 수수료 0.2%p 차이보다 D+2 정산이 실제 운영에 더 크게 걸린다는 재무팀 의견이 있었다.',
      },
      {
        statement: '개인정보는 주문 이행에 필요한 항목만 수집한다',
        rationale: '수집 항목이 늘수록 파기 절차와 위탁 고지 대상이 함께 늘어난다',
      },
    ],
    changedDocs: [
      {
        title: '사전 조사 메모',
        summary: '결제 대행사 3곳 비교표와 개인정보 수집 항목 초안을 붙였다',
      },
    ],
    openIssues: [
      {
        statement: '외주 계약서 검토 담당',
        reason: '법무 대리인을 아직 정하지 못했고, 계약 회신 기한이 다음 주 금요일이다',
      },
    ],
    resolved: [],
    forecasts: [
      {
        horizon: 'NEXT',
        statement: '킥오프 일정을 잡는다',
        reason: '사전 조사가 끝났다',
        confidence: 'HIGH',
      },
    ],
  },
  links: {
    meetings: [{ id: 7, title: '사전 조사 공유' }],
    documents: [{ id: 'c17d9a52-8f04-4e61-95b3-2a6d0b8e4f19', title: '사전 조사 메모' }],
  },
};

/** periodStart 내림차순 — 최신(미래)이 앞이다 */
const ENTRIES = [
  IN_TWO_WEEKS,
  NEXT_WEEK,
  CURRENT,
  CURRENT_STALE_FORECAST,
  LAST_WEEK,
  TWO_WEEKS_AGO,
  THREE_WEEKS_AGO,
];

/**
 * 구간 재생성 잡. 실서버는 70초쯤 걸리지만 목은 8초로 줄인다 — 폴링이 도는지,
 * 버튼이 진행 중으로 잠기는지 보는 게 목적이지 기다리는 게 목적이 아니다.
 */
const MOCK_REGENERATION_MS = 8_000;

/** 이 구간만 실패로 끝난다 — failureReason 이 화면에 어떻게 붙는지 눌러 보는 자리다 */
const FAILING_WEEK = THREE_WEEKS_AGO.periodStart;

interface MockRegenerationJob {
  jobId: number;
  periodStart: string;
  startedAt: number;
}

const jobs = new Map<number, MockRegenerationJob>();
let nextJobId = 1;

/**
 * 그 구간을 다시 요약해 낸 시각. 완료 뒤 목록의 `generatedAt` 이 실제로 바뀌어야
 * "COMPLETED → 연혁 다시 조회" 가 화면에서 확인된다(목 데이터는 그 밖엔 변할 게 없다).
 */
const regeneratedAt = new Map<string, string>();

const isRunning = (job: MockRegenerationJob) => Date.now() - job.startedAt < MOCK_REGENERATION_MS;

const error = (code: string, status: number, message: string) =>
  HttpResponse.json({ code, status, message }, { status });

export const timelineHandlers = [
  http.get('/api/projects/:projectId/timeline', () => {
    return HttpResponse.json({
      entries: ENTRIES.map((entry) => {
        const regenerated = regeneratedAt.get(entry.periodStart);
        // FORECAST 는 재생성 대상이 아니라 덮어쓸 일이 없다
        return regenerated && entry.kind === 'ACTUAL'
          ? { ...entry, generatedAt: regenerated }
          : entry;
      }),
    });
  }),

  http.post('/api/projects/:projectId/timeline/:week/regenerate', ({ params }) => {
    const week = String(params.week);

    const parsed = Date.parse(`${week}T00:00:00Z`);
    if (Number.isNaN(parsed) || kstWeekStart(parsed) !== week) {
      return error('TIMELINE_004', 400, '구간 시작일은 월요일이어야 합니다.');
    }

    // 이미 도는 잡이 있으면 거절하지 않고 그것을 돌려준다 — 서버와 같은 규칙이다
    const running = [...jobs.values()].find((job) => job.periodStart === week && isRunning(job));
    if (running) {
      return HttpResponse.json({ jobId: running.jobId }, { status: 202 });
    }

    const jobId = nextJobId++;
    jobs.set(jobId, { jobId, periodStart: week, startedAt: Date.now() });
    return HttpResponse.json({ jobId }, { status: 202 });
  }),

  http.get('/api/projects/:projectId/timeline/regenerations/:jobId', ({ params }) => {
    const job = jobs.get(Number(params.jobId));
    if (!job) return error('TIMELINE_006', 404, '재생성 작업을 찾을 수 없습니다.');

    const elapsed = Date.now() - job.startedAt;
    const failed = job.periodStart === FAILING_WEEK;
    // 첫 몇 초는 큐에 걸려 있는 PENDING — 두 상태를 다 지나가야 화면이 둘을 같게 다루는지 보인다
    const status =
      elapsed < MOCK_REGENERATION_MS / 4
        ? 'PENDING'
        : elapsed < MOCK_REGENERATION_MS
          ? 'PROCESSING'
          : failed
            ? 'FAILED'
            : 'COMPLETED';

    if (status === 'COMPLETED') regeneratedAt.set(job.periodStart, new Date().toISOString());

    return HttpResponse.json({
      jobId: job.jobId,
      periodStart: job.periodStart,
      status,
      failureReason:
        status === 'FAILED' ? '회의록 본문이 비어 있어 요약할 근거를 찾지 못했습니다.' : null,
      updatedAt: new Date().toISOString(),
    });
  }),
];
