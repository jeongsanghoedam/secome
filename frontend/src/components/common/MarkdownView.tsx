'use client';

import Link from 'next/link';
import { createContext, ReactNode, useContext } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';

/**
 * 내부 링크 가로채기. 제공자가 있으면 MarkdownView 안의 내부 링크 클릭이 먼저 여기로 오고,
 * true 를 돌려주면 페이지 이동 대신 제공자가 처리한 것으로 본다(회의 패널이 문서·회의록을
 * 패널 안 리더로 여는 데 쓴다). 처리하지 못한 내부 링크는 새 탭으로 연다 — 같은 탭이
 * 넘어가면 회의방에서 튕겨 나간다(LiveKit 연결이 끊긴다).
 */
export const MarkdownLinkInterceptContext = createContext<{
  /** basePath 없는 앱 경로(`/projects/...`)를 받아, 직접 처리했으면 true */
  openInternal: (path: string) => boolean;
} | null>(null);

/**
 * 마크다운 본문 안의 링크. 외부 링크는 항상 새 탭. 내부 경로는 {@code next/link} 로 —
 * 그래야 basePath(/dev 배포)가 붙는다. 기본은 같은 탭 이동이고, 가로채기 제공자가 있는
 * 화면(회의 패널)에서만 위 컨텍스트 규칙을 따른다.
 */
function MarkdownLink({ href, children }: { href?: string; children?: ReactNode }) {
  const intercept = useContext(MarkdownLinkInterceptContext);
  // 어시스턴트 답변의 문서 출처는 `projects/...` 상대 경로로 온다 — 앱 경로로 바로잡는다
  const normalized = href?.startsWith('projects/') ? `/${href}` : href;

  if (normalized?.startsWith('/')) {
    if (intercept) {
      return (
        <Link
          href={normalized}
          target="_blank"
          rel="noreferrer"
          onClick={(event) => {
            if (intercept.openInternal(normalized)) event.preventDefault();
          }}
        >
          {children}
        </Link>
      );
    }
    // 가로챌 곳이 없으면 새 탭 — 챗봇 대화는 컴포넌트 상태라 같은 탭으로 이동하면 사라진다
    return (
      <Link href={normalized} target="_blank" rel="noreferrer">
        {children}
      </Link>
    );
  }
  return (
    <a href={normalized} target="_blank" rel="noreferrer">
      {children}
    </a>
  );
}

/** GFM 마크다운 렌더(.chat-markdown 스타일). 챗봇 답변·회의방의 문서/회의록이 함께 쓴다. */
export function MarkdownView({
  children,
  className = '',
}: {
  children: string;
  className?: string;
}) {
  return (
    <div className={`chat-markdown text-text-primary break-words ${className}`}>
      <ReactMarkdown remarkPlugins={[remarkGfm]} components={{ a: MarkdownLink }}>
        {children}
      </ReactMarkdown>
    </div>
  );
}
