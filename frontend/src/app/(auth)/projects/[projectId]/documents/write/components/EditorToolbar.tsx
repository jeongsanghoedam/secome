'use client';

import { Editor } from '@tiptap/react';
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
import { ReactNode, useEffect, useState } from 'react';

import { Tooltip } from '@/components/common';

interface EditorToolbarProps {
  editor: Editor | null;
}

interface ToolbarButtonProps {
  onClick: () => void;
  isActive?: boolean;
  label: string;
  children: ReactNode;
}

function ToolbarButton({ onClick, isActive, label, children }: ToolbarButtonProps) {
  return (
    <Tooltip content={label} position="top">
      <button
        type="button"
        onClick={onClick}
        aria-label={label}
        aria-pressed={isActive}
        className={`inline-flex h-8 w-8 items-center justify-center rounded-[var(--radius-sm)] transition-colors ${
          isActive
            ? 'bg-bg-active text-text-primary'
            : 'text-text-secondary hover:bg-bg-hover hover:text-text-primary'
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

export function EditorToolbar({ editor }: EditorToolbarProps) {
  const [, setTick] = useState(0);

  useEffect(() => {
    if (!editor) return;

    const handleTransaction = () => {
      setTick((t) => t + 1);
    };

    editor.on('transaction', handleTransaction);
    return () => {
      editor.off('transaction', handleTransaction);
    };
  }, [editor]);

  const [offset, setOffset] = useState(0);

  useEffect(() => {
    const container = document.getElementById('document-scroll-container');
    if (!container) return;

    let lastScrollY = container.scrollTop;
    let timeoutId: number;

    const handleScroll = () => {
      const currentScrollY = container.scrollTop;
      const deltaY = currentScrollY - lastScrollY;
      
      const maxOffset = 20;
      let newOffset = -deltaY * 0.5;
      if (newOffset > maxOffset) newOffset = maxOffset;
      if (newOffset < -maxOffset) newOffset = -maxOffset;
      
      setOffset(newOffset);
      lastScrollY = currentScrollY;

      clearTimeout(timeoutId);
      timeoutId = window.setTimeout(() => {
        setOffset(0);
      }, 150);
    };

    container.addEventListener('scroll', handleScroll, { passive: true });
    return () => {
      container.removeEventListener('scroll', handleScroll);
      clearTimeout(timeoutId);
    };
  }, []);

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
      className="bg-bg-primary border-border flex flex-row lg:flex-col items-center gap-0.5 rounded-[var(--radius-md)] border shadow-lg p-2 lg:sticky lg:top-6"
      style={{
        transform: `translateY(${offset}px)`,
        transition: offset === 0 ? 'transform 0.4s cubic-bezier(0.175, 0.885, 0.32, 1.275)' : 'none',
        willChange: 'transform'
      }}
    >
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleHeading({ level: 2 }).run()}
        isActive={editor.isActive('heading', { level: 2 })}
        label="제목 1 (H2)"
      >
        <Heading1 size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleHeading({ level: 3 }).run()}
        isActive={editor.isActive('heading', { level: 3 })}
        label="제목 2 (H3)"
      >
        <Heading2 size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleHeading({ level: 4 }).run()}
        isActive={editor.isActive('heading', { level: 4 })}
        label="제목 3 (H4)"
      >
        <Heading3 size={16} />
      </ToolbarButton>

      <ToolbarDivider />

      <ToolbarButton
        onClick={() => editor.chain().focus().toggleBold().run()}
        isActive={editor.isActive('bold')}
        label="굵게"
      >
        <Bold size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleUnderline().run()}
        isActive={editor.isActive('underline')}
        label="밑줄"
      >
        <Underline size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleStrike().run()}
        isActive={editor.isActive('strike')}
        label="취소선"
      >
        <Strikethrough size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleCodeBlock().run()}
        isActive={editor.isActive('codeBlock')}
        label="코드 블록"
      >
        <Code size={16} />
      </ToolbarButton>

      <ToolbarDivider />

      <ToolbarButton
        onClick={() => editor.chain().focus().toggleBulletList().run()}
        isActive={editor.isActive('bulletList')}
        label="글머리 기호 목록"
      >
        <List size={16} />
      </ToolbarButton>
      <ToolbarButton
        onClick={() => editor.chain().focus().toggleOrderedList().run()}
        isActive={editor.isActive('orderedList')}
        label="번호 매기기 목록"
      >
        <ListOrdered size={16} />
      </ToolbarButton>

      <ToolbarDivider />

      <ToolbarButton onClick={handleSetLink} isActive={editor.isActive('link')} label="링크">
        <Link2 size={16} />
      </ToolbarButton>
    </div>
  );
}
