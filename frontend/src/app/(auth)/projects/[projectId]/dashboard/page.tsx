'use client';

import {
  Activity,
  ChartPie,
  FileText,
  Key,
  PenLine,
  Plus,
  Tags,
  UserPlus,
  Users,
  Video,
} from 'lucide-react';
import { useParams, usePathname, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect, useMemo, useRef } from 'react';

import { Badge, Button, dialog } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { CreateMeetingDialog } from '@/components/meeting/CreateMeetingDialog';
import { InitialDocsDialog } from '@/components/setup/InitialDocsDialog';
import {
  DOCUMENT_CATEGORY_LABELS,
  useProjectDocuments,
  type DocumentSummary,
} from '@/hooks/useDocuments';
import { useLatestMinutes } from '@/hooks/useLatestMinutes';
import { useMeetings, type Meeting } from '@/hooks/useMeetings';
import { useMyProjectRole } from '@/hooks/useProjects';
import { formatRelativeTime } from '@/lib/utils';

import { AddMemberDialog } from './components/AddMemberDialog';
import { CategoryChart, CATEGORY_COLORS } from './components/CategoryChart';
import { DashboardRow, DashboardSection } from './components/DashboardSection';
import { InviteCodeDialog } from './components/InviteCodeDialog';
import { StatTiles } from './components/StatTiles';
import { TimelineWidget } from './components/TimelineWidget';
import { WeeklyActivityChart } from './components/WeeklyActivityChart';

/** 섹션마다 보여줄 최대 행 수. 넘는 것은 '전체 보기'로 넘긴다. */
const ROWS_PER_SECTION = 5;
/** 이 시간 안에 시작하는 회의에 '곧 시작' 배지를 단다 */
const SOON_MS = 30 * 60 * 1000;

const timeFormat = new Intl.DateTimeFormat('ko-KR', { hour: '2-digit', minute: '2-digit' });
const dateTimeFormat = new Intl.DateTimeFormat('ko-KR', {
  month: 'long',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

function isToday(iso: string): boolean {
  const date = new Date(iso);
  const now = new Date();
  return (
    date.getFullYear() === now.getFullYear() &&
    date.getMonth() === now.getMonth() &&
    date.getDate() === now.getDate()
  );
}

/** 회의록 미리보기용 — 마크다운 기호·HTML 태그(수정 후 본문)를 걷어낸 앞부분만 남긴다 */
function stripToPreview(content: string): string {
  return content
    .replace(/<[^>]+>/g, ' ')
    .replace(/```[\s\S]*?```/g, ' ')
    .replace(/[#>*`_~|[\]()-]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 200);
}

function meetingBadge(meeting: Meeting) {
  const diff = Date.parse(meeting.startAt) - Date.now();
  if (diff <= 0) return <Badge variant="success">진행 중</Badge>;
  if (diff <= SOON_MS) return <Badge variant="warning">곧 시작</Badge>;
  return undefined;
}

function DashboardContent() {
  const router = useRouter();
  const pathname = usePathname();
  const { projectId } = useParams<{ projectId: string }>();
  const isLeader = useMyProjectRole(projectId) === 'LEADER';
  const basePath = `/projects/${projectId}`;

  // 프로젝트 생성 직후 리다이렉트에만 붙는 1회성 플래그 — 열자마자 지워서
  // 새로고침·재방문에는 다시 뜨지 않는다. 리더 판별은 다이얼로그가 스스로 한다.
  const showSetup = useSearchParams().get('setup') === '1';
  const openedRef = useRef(false);
  useEffect(() => {
    if (!showSetup || openedRef.current) return;
    openedRef.current = true;
    router.replace(pathname);
    dialog.open(<InitialDocsDialog projectId={projectId} showIntro />, {
      className: 'max-w-xl',
    });
  }, [showSetup, projectId, router, pathname]);

  // 목록 API 는 종료·취소된 회의를 이미 걸러 주고, 시간순 정렬은 useMeetings 가 맡는다 —
  // 여기서는 오늘/그 이후로만 나눈다.
  const { data: meetings = [], isLoading: meetingsLoading } = useMeetings(projectId);
  const { todayMeetings, upcomingMeetings } = useMemo(
    () => ({
      todayMeetings: meetings.filter((meeting) => isToday(meeting.startAt)),
      upcomingMeetings: meetings.filter(
        (meeting) => !isToday(meeting.startAt) && Date.parse(meeting.startAt) > Date.now(),
      ),
    }),
    [meetings],
  );

  const { data: latestMinutes, isLoading: minutesLoading } = useLatestMinutes(projectId);

  // 한 번 받아 여러 섹션(작성순·갱신순·차트 2개)이 나눠 쓴다
  const { data: documents = [], isLoading: documentsLoading } = useProjectDocuments(projectId);
  const recentlyUpdated = useMemo(
    () => [...documents].sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt)),
    [documents],
  );

  const openCreateMeeting = () => dialog.open(<CreateMeetingDialog projectId={projectId} />);

  const categoryDot = (document: DocumentSummary) => (
    <span
      className={`h-2 w-2 shrink-0 rounded-full ${
        (CATEGORY_COLORS[document.category] ?? CATEGORY_COLORS.OTHER).dot
      }`}
    />
  );
  const documentMeta = (document: DocumentSummary, at: string) =>
    `${DOCUMENT_CATEGORY_LABELS[document.category] ?? '기타'} · ${formatRelativeTime(at)}`;

  return (
    <div className="flex h-full flex-col">
      <GlobalHeaderPortal slot="left">
        {/* 아이콘은 사이드바 항목과 같은 것을 쓰고, 색은 옆 텍스트를 따라간다(색을 지정하지 않는다) */}
        <h1 className="text-h3 flex min-w-0 items-center gap-2 font-semibold">
          <ChartPie size={16} className="shrink-0" />
          <span className="truncate">대시보드</span>
        </h1>
      </GlobalHeaderPortal>
      <GlobalHeaderPortal slot="actions">
        {/* 헤더 안 버튼은 알림 벨과 같은 배경 없는(ghost) 스타일로 통일한다 */}
        <Button size="sm" variant="ghost" className="flex gap-1.5" onClick={openCreateMeeting}>
          <Plus size={14} /> 회의 만들기
        </Button>
        {/* 초대·초대 코드는 서버가 리더만 허용한다(PROJECT_001) — 리더에게만 보여준다 */}
        {isLeader && (
          <>
            <Button
              size="sm"
              variant="ghost"
              className="flex gap-1.5"
              onClick={() => dialog.open(<AddMemberDialog projectId={projectId} />)}
            >
              <UserPlus size={14} /> 멤버 초대
            </Button>
            <Button
              size="sm"
              variant="ghost"
              className="flex gap-1.5"
              onClick={() => dialog.open(<InviteCodeDialog projectId={projectId} />)}
            >
              <Key size={14} /> 초대 코드
            </Button>
          </>
        )}
      </GlobalHeaderPortal>

      <div className="min-h-0 flex-1 overflow-y-auto">
        <div className="mx-auto flex w-full max-w-(--content-max-width) flex-col gap-6 px-6 py-6">
          <StatTiles
            projectId={projectId}
            todayMeetingCount={todayMeetings.length}
            upcomingMeetingCount={meetings.length}
            documentCount={documents.length}
            meetingsLoading={meetingsLoading}
            documentsLoading={documentsLoading}
          />

          {/* 숫자 타일(지금) 바로 아래 — '다음 주 → 이번 주 → 지난주'를 세로로 쌓아
              타임라인 페이지와 같은 시간 방향(미래가 위)으로 읽히게 한다. 폭을 전부 쓰는 것은
              칸마다 머리말 두 줄이 잘리지 않고 들어가야 해서다. */}
          <TimelineWidget projectId={projectId} />

          {/* 카드가 경계를 만들므로 간격은 한 단 좁힌다 */}
          <div className="grid gap-6 lg:grid-cols-2">
            {/* 빈 상태에 회의 만들기를 두지 않는다 — 헤더 액션에 이미 있다 */}
            <DashboardSection
              title="오늘 진행할 회의"
              icon={Video}
              isLoading={meetingsLoading}
              isEmpty={todayMeetings.length === 0 && upcomingMeetings.length === 0}
              emptyText="예정된 회의가 없습니다."
            >
              {todayMeetings.map((meeting) => (
                <DashboardRow
                  key={meeting.id}
                  title={meeting.title}
                  badge={meetingBadge(meeting)}
                  meta={`${timeFormat.format(new Date(meeting.startAt))} 시작 · ${formatRelativeTime(meeting.startAt)}${
                    meeting.hostName ? ` · ${meeting.hostName}` : ''
                  }`}
                  right={
                    <>
                      <Users size={14} /> {meeting.participantCount}
                    </>
                  }
                  href={`${basePath}/meetings/${meeting.id}/entry`}
                />
              ))}
              {todayMeetings.length === 0 && (
                <p className="text-text-muted px-2 py-3 text-sm">오늘 예정된 회의가 없습니다.</p>
              )}
              {upcomingMeetings.length > 0 && (
                <>
                  <p className="text-text-muted mt-4 mb-1 px-2 text-xs font-medium">
                    다가오는 회의
                  </p>
                  {upcomingMeetings.slice(0, 3).map((meeting) => (
                    <DashboardRow
                      key={meeting.id}
                      title={meeting.title}
                      meta={`${dateTimeFormat.format(new Date(meeting.startAt))}${
                        meeting.hostName ? ` · ${meeting.hostName}` : ''
                      }`}
                      right={
                        <>
                          <Users size={14} /> {meeting.participantCount}
                        </>
                      }
                      href={`${basePath}/meetings/${meeting.id}/entry`}
                    />
                  ))}
                </>
              )}
            </DashboardSection>

            <DashboardSection
              title="최신 회의록"
              // 사이드바의 회의록 아이콘과 같은 것으로 — 같은 기능을 두 곳에서 다른 그림으로
              // 부르지 않는다. 색은 다른 대시보드 섹션과 같은 기본값(text-secondary)이다.
              icon={FileText}
              href={`${basePath}/minutes`}
              isLoading={minutesLoading}
              isEmpty={!latestMinutes}
              emptyText="아직 작성된 회의록이 없습니다."
            >
              {latestMinutes && (
                <DashboardRow
                  title={latestMinutes.minutes.title}
                  meta={`${formatRelativeTime(latestMinutes.minutes.updatedAt)} 갱신`}
                  description={stripToPreview(latestMinutes.minutes.content)}
                  href={`${basePath}/minutes/${latestMinutes.meeting.id}`}
                />
              )}
            </DashboardSection>

            <DashboardSection
              title="최근 7일 문서 활동"
              icon={Activity}
              isLoading={documentsLoading}
              isEmpty={documents.length === 0}
              emptyText="아직 문서 활동이 없습니다."
            >
              <WeeklyActivityChart documents={documents} />
            </DashboardSection>

            <DashboardSection
              title="문서 카테고리"
              icon={Tags}
              isLoading={documentsLoading}
              isEmpty={documents.length === 0}
              emptyText="문서가 생기면 카테고리 분포가 표시됩니다."
            >
              <CategoryChart documents={documents} />
            </DashboardSection>

            <DashboardSection
              title="최근 작성한 문서"
              icon={FileText}
              href={`${basePath}/documents`}
              isLoading={documentsLoading}
              isEmpty={documents.length === 0}
              emptyText="작성된 문서가 없습니다."
            >
              {documents.slice(0, ROWS_PER_SECTION).map((document) => (
                <DashboardRow
                  key={document.id}
                  title={document.title}
                  leading={categoryDot(document)}
                  meta={documentMeta(document, document.createdAt)}
                  href={`${basePath}/documents/${document.id}`}
                />
              ))}
            </DashboardSection>

            <DashboardSection
              title="최근 갱신한 문서"
              icon={PenLine}
              href={`${basePath}/documents`}
              isLoading={documentsLoading}
              isEmpty={recentlyUpdated.length === 0}
              emptyText="갱신된 문서가 없습니다."
            >
              {recentlyUpdated.slice(0, ROWS_PER_SECTION).map((document) => (
                <DashboardRow
                  key={document.id}
                  title={document.title}
                  leading={categoryDot(document)}
                  meta={documentMeta(document, document.updatedAt)}
                  href={`${basePath}/documents/${document.id}`}
                />
              ))}
            </DashboardSection>
          </div>
        </div>
      </div>
    </div>
  );
}

export default function DashboardPage() {
  // useSearchParams 는 Suspense 경계가 필요하다 (문서 탐색기와 같은 패턴)
  return (
    <Suspense fallback={null}>
      <DashboardContent />
    </Suspense>
  );
}
