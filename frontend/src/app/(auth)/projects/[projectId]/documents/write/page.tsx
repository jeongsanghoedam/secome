'use client';

import Link from '@tiptap/extension-link';
import Underline from '@tiptap/extension-underline';
import { EditorContent, useEditor } from '@tiptap/react';
import StarterKit from '@tiptap/starter-kit';
import { ArrowLeft } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Tooltip } from '@/components/common';

import { EditorToolbar } from './components/EditorToolbar';

export default function DocumentWritePage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();

  const editor = useEditor({
    immediatelyRender: false,
    extensions: [
      StarterKit,
      Underline,
      Link.configure({
        openOnClick: false,
        autolink: true,
      }),
    ],
    content: '<p></p>',
    editorProps: {
      attributes: {
        class: 'h-full focus:outline-none',
      },
    },
  });

  return (
    <div
      id="document-scroll-container"
      className="bg-bg-tertiary relative h-screen overflow-x-hidden overflow-y-auto p-6"
    >
      <div className="relative mx-auto max-w-4xl">
        <div className="fixed top-6 left-6 z-50">
          <Tooltip content="문서 목록으로" position="right">
            <button
              type="button"
              onClick={() => router.push(`/projects/${projectId}/documents`)}
              className="flex h-10 w-10 items-center justify-center rounded-full bg-bg-primary text-text-secondary shadow-md transition-colors hover:bg-bg-hover hover:text-text-primary"
              aria-label="문서 목록으로"
            >
              <ArrowLeft size={20} />
            </button>
          </Tooltip>
        </div>

        <div className="relative mt-4 flex items-start gap-6">
          {/* A4 용지 스타일 에디터 컨텐츠 */}
          <div
            className="bg-bg-primary border-border relative z-10 mx-auto flex min-h-[1123px] w-[794px] shrink-0 cursor-text flex-col rounded-none border px-16 py-20 shadow-[0_12px_48px_rgba(0,0,0,0.12)]"
            onClick={() => {
              if (editor && !editor.isFocused) {
                editor.commands.focus('end');
              }
            }}
          >
            <input
              type="text"
              placeholder="제목 없는 문서"
              className="text-text-primary placeholder:text-text-muted mb-8 w-full cursor-text bg-transparent text-center text-[40px] leading-tight font-bold outline-none"
              onClick={(e) => e.stopPropagation()}
            />
            <EditorContent editor={editor} className="flex-1" />
          </div>

          {/* 툴바 영역 (lg 미만: 하단 플로팅, lg 이상: 우측 플로팅) */}
          <div className="fixed bottom-6 left-1/2 z-50 -translate-x-1/2 lg:absolute lg:bottom-auto lg:left-full lg:top-0 lg:ml-6 lg:h-full lg:translate-x-0">
            <EditorToolbar editor={editor} />
          </div>
        </div>
      </div>
    </div>
  );
}
