'use client';

import { Editor, useEditorState } from '@tiptap/react';
import {
  Bold,
  Code,
  Heading1,
  Heading2,
  Heading3,
  Link2,
  List,
  ListOrdered,
  Strikethrough,
  Underline,
} from 'lucide-react';
import { ReactNode, RefObject, useEffect, useRef } from 'react';

import { Tooltip } from '@/components/common';

interface EditorToolbarProps {
  editor: Editor | null;
  /** 스크롤을 따라 툴바가 살짝 밀리게 할 컨테이너. 없으면 애니메이션만 빠진다. */
  scrollContainerRef?: RefObject<HTMLElement | null>;
}

interface ToolbarButtonProps {
  onClick: () => void;
  isActive?: boolean;
  label: string;
  children: ReactNode;
}

/** 스크롤 한 번에 툴바가 밀릴 수 있는 최대 거리(px). */
const MAX_OFFSET = 20;
/** 스크롤이 멎었다고 보고 제자리로 돌아가기까지의 시간(ms). */
const SETTLE_DELAY = 150;

function ToolbarButton({ onClick, isActive, label, children }: ToolbarButtonProps) {
  return (
    <Tooltip content={label} position="top">
      <button
        type="button"
        onClick={onClick}
        aria-label={label}
        aria-pressed={isActive}
        className={`inline-flex h-8 w-8 items-center justify-center rounded-sm transition-colors ${
          isActive
            ? 'bg-bg-active text-text-primary'
            : 'text-text-secondary hover:bg-msg-hover hover:text-text-primary'
        }`}
      >
        {children}
      </button>
    </Tooltip>
  );
}

function ToolbarDivider() {
  return <div className="bg-border mx-1 my-0 h-5 w-px lg:mx-0 lg:my-1 lg:h-px lg:w-5" />;
}

export function EditorToolbar({ editor, scrollContainerRef }: EditorToolbarProps) {
  const barRef = useRef<HTMLDivElement>(null);

  // 버튼에 필요한 활성 여부만 구독한다. transaction 마다 통째로 리렌더하면
  // 글자를 칠 때마다 버튼 12개와 그 툴팁이 전부 다시 그려진다.
  const active = useEditorState({
    editor,
    selector: ({ editor }) => ({
      h2: editor?.isActive('heading', { level: 2 }) ?? false,
      h3: editor?.isActive('heading', { level: 3 }) ?? false,
      h4: editor?.isActive('heading', { level: 4 }) ?? false,
      bold: editor?.isActive('bold') ?? false,
      underline: editor?.isActive('underline') ?? false,
      strike: editor?.isActive('strike') ?? false,
      codeBlock: editor?.isActive('codeBlock') ?? false,
      bulletList: editor?.isActive('bulletList') ?? false,
      orderedList: editor?.isActive('orderedList') ?? false,
      link: editor?.isActive('link') ?? false,
    }),
  });

  useEffect(() => {
    const container = scrollContainerRef?.current;
    const bar = barRef.current;
    if (!container || !bar) return;

    let lastScrollTop = container.scrollTop;
    let settleTimer: number;

    const handleScroll = () => {
      const delta = container.scrollTop - lastScrollTop;
      lastScrollTop = container.scrollTop;

      // 상태가 아니라 스타일을 직접 쓴다 — 스크롤 한 프레임마다 리렌더할 이유가 없다.
      const offset = Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, -delta * 0.5));
      bar.style.transition = 'none';
      bar.style.transform = `translateY(${offset}px)`;

      clearTimeout(settleTimer);
      settleTimer = window.setTimeout(() => {
        // 인라인 값을 지우면 클래스에 있는 transition 을 타고 제자리로 돌아간다.
        bar.style.transition = '';
        bar.style.transform = '';
      }, SETTLE_DELAY);
    };

    container.addEventListener('scroll', handleScroll, { passive: true });
    return () => {
      container.removeEventListener('scroll', handleScroll);
      clearTimeout(settleTimer);
    };
  }, [scrollContainerRef]);

  if (!editor) return null;

  const handleSetLink = () => {
    const previousUrl = editor.getAttributes('link').href as string | undefined;
    const url = window.prompt('링크 URL을 입력하세요', previousUrl ?? '');

    if (url === null) return;

    if (url === '') {
      editor.chain().focus().extendMarkRange('link').unsetLink().run();
      return;
    }

    editor.chain().focus().extendMarkRange('link').setLink({ href: url }).run();
  };

  return (
    <div
      ref={barRef}
      // 콘텐츠 위에 뜨는 부유 요소 — 그림자(dropdown)만 쓰고 테두리는 겹치지 않는다
      className="bg-bg-primary shadow-dropdown flex flex-row items-center gap-0.5 rounded-md p-2 transition-transform duration-300 ease-out lg:sticky lg:top-6 lg:flex-col"
    >
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleHeading({ level: 2 }).run()}
        isActive={active?.h2}
        label="제목 1"
      >
        <Heading1 size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleHeading({ level: 3 }).run()}
        isActive={active?.h3}
        label="제목 2"
      >
        <Heading2 size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleHeading({ level: 4 }).run()}
        isActive={active?.h4}
        label="제목 3"
      >
        <Heading3 size={16} />
      </ToolbarButton>

      <ToolbarDivider />

      <ToolbarButton
        onClick={() => editor.chain().focus().toggleBold().run()}
        isActive={active?.bold}
        label="굵게"
      >
        <Bold size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleUnderline().run()}
        isActive={active?.underline}
        label="밑줄"
      >
        <Underline size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleStrike().run()}
        isActive={active?.strike}
        label="취소선"
      >
        <Strikethrough size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleCodeBlock().run()}
        isActive={active?.codeBlock}
        label="코드 블록"
      >
        <Code size={16} />
      </ToolbarButton>

      <ToolbarDivider />

      <ToolbarButton
        onClick={() => editor.chain().focus().toggleBulletList().run()}
        isActive={active?.bulletList}
        label="글머리 기호 목록"
      >
        <List size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleOrderedList().run()}
        isActive={active?.orderedList}
        label="번호 매기기 목록"
      >
        <ListOrdered size={16} />
      </ToolbarButton>

      <ToolbarDivider />

      <ToolbarButton onClick={handleSetLink} isActive={active?.link} label="링크">
        <Link2 size={16} />
      </ToolbarButton>
    </div>
  );
}
