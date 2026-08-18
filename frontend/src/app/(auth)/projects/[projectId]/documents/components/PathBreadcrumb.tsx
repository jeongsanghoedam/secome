'use client';

import { ChevronRight, FileText, Folder } from 'lucide-react';
import Link from 'next/link';

export interface BreadcrumbItem {
  id: string;
  name: string;
  type: 'FOLDER' | 'DOCUMENT';
  /** 있으면 Link 로 렌더 */
  href?: string;
  /** 있으면 button 으로 렌더 */
  onClick?: () => void;
  /** 현재 위치 강조 */
  current?: boolean;
}

const SEGMENT_BASE = 'flex items-center gap-1 truncate rounded px-1.5 py-0.5';
// 흰 표면(00) 위 행 hover 는 02(msg-hover) — 03 은 너무 진하다 (AGENTS.md 상태 규칙)
const SEGMENT_LINK = `${SEGMENT_BASE} text-text-secondary hover:bg-msg-hover hover:text-text-primary`;
const SEGMENT_CURRENT = `${SEGMENT_BASE} text-text-primary font-medium`;

function SegmentContent({ item }: { item: BreadcrumbItem }) {
  return (
    <>
      {item.type === 'FOLDER' ? (
        <Folder size={14} className="shrink-0" />
      ) : (
        <FileText size={14} className="shrink-0" />
      )}
      <span className="truncate">{item.name}</span>
    </>
  );
}

function Segment({ item }: { item: BreadcrumbItem }) {
  const className = item.current ? SEGMENT_CURRENT : SEGMENT_LINK;
  if (item.href) {
    return (
      <Link href={item.href} className={className}>
        <SegmentContent item={item} />
      </Link>
    );
  }
  if (item.onClick) {
    return (
      <button type="button" onClick={item.onClick} className={className}>
        <SegmentContent item={item} />
      </button>
    );
  }
  return (
    <span className={className}>
      <SegmentContent item={item} />
    </span>
  );
}

/** 문서 목록·상세가 공유하는 경로 브레드크럼. 폴더는 폴더 아이콘, 문서는 파일 아이콘을 붙인다. */
export function PathBreadcrumb({
  root,
  items,
}: {
  root: { href?: string; onClick?: () => void; current?: boolean };
  items: BreadcrumbItem[];
}) {
  const rootClass = `${SEGMENT_BASE} shrink-0 ${
    root.current
      ? 'text-text-primary font-medium'
      : 'text-text-secondary hover:bg-msg-hover hover:text-text-primary'
  }`;
  const rootContent = (
    <>
      {/* 사이드바의 '문서' 항목과 같은 아이콘. 색은 지정하지 않아 옆 텍스트를 따라간다 */}
      <Folder size={14} className="shrink-0" />
      문서
    </>
  );

  return (
    <nav className="flex min-w-0 flex-wrap items-center gap-1 text-sm" aria-label="현재 경로">
      {root.href ? (
        <Link href={root.href} className={rootClass}>
          {rootContent}
        </Link>
      ) : (
        <button type="button" onClick={root.onClick} className={rootClass}>
          {rootContent}
        </button>
      )}
      {items.map((item) => (
        <span key={item.id} className="flex min-w-0 items-center gap-1">
          <ChevronRight size={14} className="text-text-muted shrink-0" />
          <Segment item={item} />
        </span>
      ))}
    </nav>
  );
}
