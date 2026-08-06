'use client';

import { ChevronLeft, FileText, ScrollText } from 'lucide-react';
import { ReactNode, useMemo } from 'react';

import { Loader, MarkdownView } from '@/components/common';
import {
  DOCUMENT_CATEGORY_LABELS,
  DocumentSummary,
  useDocument,
  useProjectDocuments,
} from '@/hooks/useDocuments';
import { useEndedMeetings } from '@/hooks/useEndedMeetings';
import { useMeetingDocuments } from '@/hooks/useMeetingDocuments';
import { useMinutes } from '@/hooks/useMinutes';
import { formatRelativeTime } from '@/lib/utils';

/** 리더에 열린 항목. 제목은 목록에서 알던 값 — 조회가 끝나면 응답의 제목이 우선한다 */
export interface OpenItem {
  id: string;
  title: string;
}

/** 목록 → 본문 두 단계를 같은 틀로 쓴다. 회의방을 벗어나지 않고 패널 안에서만 오간다. */
function Reader({
  title,
  meta,
  onBack,
  children,
}: {
  title: string;
  meta?: string;
  onBack: () => void;
  children: ReactNode;
}) {
  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="border-border flex shrink-0 items-center gap-2 border-b px-3 py-2">
        <button
          type="button"
          onClick={onBack}
          title="목록으로"
          className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 shrink-0 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
        >
          <ChevronLeft size={16} />
        </button>
        <div className="min-w-0">
          <p className="text-text-primary truncate text-sm font-medium">{title}</p>
          {meta && <p className="text-text-muted truncate text-xs">{meta}</p>}
        </div>
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto p-3">{children}</div>
    </div>
  );
}

function ListRow({
  icon,
  title,
  meta,
  onClick,
}: {
  icon: ReactNode;
  title: string;
  meta: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="hover:bg-msg-hover flex w-full items-center gap-2.5 px-4 py-2 text-left transition-colors"
    >
      <span className="shrink-0">{icon}</span>
      <span className="min-w-0 flex-1">
        <span className="text-text-primary block truncate text-sm">{title}</span>
        <span className="text-text-muted block truncate text-xs">{meta}</span>
      </span>
    </button>
  );
}

function PanelLoader() {
  return (
    <div className="flex flex-1 items-center justify-center py-8">
      <Loader />
    </div>
  );
}

function EmptyText({ children }: { children: ReactNode }) {
  return <p className="text-text-muted px-4 py-6 text-center text-xs">{children}</p>;
}

function DocumentReader({
  documentId,
  title,
  onBack,
}: {
  documentId: string;
  title: string;
  onBack: () => void;
}) {
  const { data: document, isLoading, isError } = useDocument(documentId);

  return (
    <Reader title={document?.title ?? title} onBack={onBack}>
      {isLoading ? (
        <PanelLoader />
      ) : isError || !document ? (
        <EmptyText>문서를 불러오지 못했습니다.</EmptyText>
      ) : (
        // 본문은 마크다운으로 저장된다 (ADR 0017)
        <MarkdownView className="text-sm leading-relaxed">{document.content}</MarkdownView>
      )}
    </Reader>
  );
}

/**
 * 문서 탭 — 트리 없이 평평한 목록. 회의 중에는 위치보다 빨리 찾는 것이 중요하다.
 * 열린 항목은 패널이 든다 — 챗봇 답변의 문서 링크도 이 리더로 열어야 해서다.
 */
export function DocumentsTab({
  projectId,
  open,
  onOpen,
}: {
  projectId: string;
  open: OpenItem | null;
  onOpen: (item: OpenItem | null) => void;
}) {
  const { data: documents = [], isLoading } = useProjectDocuments(projectId);

  if (open) {
    return <DocumentReader documentId={open.id} title={open.title} onBack={() => onOpen(null)} />;
  }

  if (isLoading) return <PanelLoader />;
  if (documents.length === 0) return <EmptyText>프로젝트 문서가 없습니다.</EmptyText>;

  return (
    <div className="min-h-0 flex-1 overflow-y-auto py-2">
      {documents.map((document) => (
        <ListRow
          key={document.id}
          icon={<FileText size={16} className="text-badge" />}
          title={document.title}
          meta={`${DOCUMENT_CATEGORY_LABELS[document.category] ?? '기타'} · ${formatRelativeTime(document.updatedAt)}`}
          onClick={() => onOpen({ id: document.id, title: document.title })}
        />
      ))}
    </div>
  );
}

/**
 * 참고 문서 탭 — 회의 입장 페이지에서 이 회의에 붙여 둔 문서만 모아 보여준다.
 * 회의 중에 "그 문서"를 전체 목록에서 다시 찾지 않게 하는 것이 이 탭의 전부다.
 *
 * 서버는 문서 id 만 준다(GET /meetings/{id}/documents) — 제목·분류는 프로젝트 문서 목록에서
 * 채운다. 문서 탭과 같은 쿼리라 캐시를 공유해 추가 요청이 나가지 않는다.
 * 고른 순서를 그대로 두고, 그사이 삭제된 문서는 조용히 빠진다(목록에서 찾을 수 없다).
 */
export function ReferenceDocsTab({
  projectId,
  meetingId,
  open,
  onOpen,
}: {
  projectId: string;
  meetingId: string;
  open: OpenItem | null;
  onOpen: (item: OpenItem | null) => void;
}) {
  const { data: references = [], isLoading: referencesLoading } = useMeetingDocuments(meetingId);
  const { data: documents = [], isLoading: documentsLoading } = useProjectDocuments(projectId);

  const items = useMemo(() => {
    const byId = new Map(documents.map((document) => [document.id, document]));
    return references
      .map((reference) => byId.get(reference.documentId))
      .filter((document): document is DocumentSummary => !!document);
  }, [references, documents]);

  if (open) {
    return <DocumentReader documentId={open.id} title={open.title} onBack={() => onOpen(null)} />;
  }

  if (referencesLoading || documentsLoading) return <PanelLoader />;
  if (items.length === 0) {
    return (
      <EmptyText>이 회의에 붙여 둔 참고 문서가 없습니다. 입장 페이지에서 고를 수 있어요.</EmptyText>
    );
  }

  return (
    <div className="min-h-0 flex-1 overflow-y-auto py-2">
      {items.map((document) => (
        <ListRow
          key={document.id}
          icon={<FileText size={16} className="text-badge" />}
          title={document.title}
          meta={`${DOCUMENT_CATEGORY_LABELS[document.category] ?? '기타'} · ${formatRelativeTime(document.updatedAt)}`}
          onClick={() => onOpen({ id: document.id, title: document.title })}
        />
      ))}
    </div>
  );
}

function MinutesReader({
  meetingId,
  title,
  onBack,
}: {
  meetingId: string;
  title: string;
  onBack: () => void;
}) {
  const { data: minutes, isLoading, isError } = useMinutes(meetingId);

  return (
    <Reader title={minutes?.title ?? title} onBack={onBack}>
      {isLoading ? (
        <PanelLoader />
      ) : isError ? (
        <EmptyText>회의록을 불러오지 못했습니다.</EmptyText>
      ) : !minutes ? (
        <EmptyText>이 회의는 아직 회의록이 없습니다.</EmptyText>
      ) : (
        <MarkdownView className="text-sm leading-relaxed">{minutes.content}</MarkdownView>
      )}
    </Reader>
  );
}

/** 회의록 탭 — 지난 회의의 회의록 본문만 보여준다. 대화 로그·문서 갱신은 회의록 페이지 몫이다. */
export function MinutesTab({
  projectId,
  open,
  onOpen,
}: {
  projectId: string;
  open: OpenItem | null;
  onOpen: (item: OpenItem | null) => void;
}) {
  const { data: meetings = [], isLoading } = useEndedMeetings(projectId);

  if (open) {
    return <MinutesReader meetingId={open.id} title={open.title} onBack={() => onOpen(null)} />;
  }

  if (isLoading) return <PanelLoader />;
  if (meetings.length === 0) return <EmptyText>지난 회의가 없습니다.</EmptyText>;

  return (
    <div className="min-h-0 flex-1 overflow-y-auto py-2">
      {meetings.map((meeting) => (
        <ListRow
          key={meeting.id}
          icon={<ScrollText size={16} className="text-text-secondary" />}
          title={meeting.title}
          meta={`${formatRelativeTime(meeting.endedAt)} 종료`}
          onClick={() => onOpen({ id: String(meeting.id), title: meeting.title })}
        />
      ))}
    </div>
  );
}
