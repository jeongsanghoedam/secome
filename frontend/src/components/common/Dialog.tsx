'use client';

import { X } from 'lucide-react';
import { ReactNode, useEffect, useRef } from 'react';
import { create } from 'zustand';

export interface DialogOptions {
  className?: string;
  /** 화면 전체를 채우는 다이얼로그. 뷰포트 중앙 한 점에서 확장되며 열린다 (그래프 뷰 전용으로 도입) */
  fullscreen?: boolean;
}

interface DialogEntry {
  id: number;
  content: ReactNode;
  options: DialogOptions;
}

/**
 * 열린 다이얼로그를 스택으로 쌓는다.
 *
 * 슬롯이 하나였을 때는 다이얼로그 위에 다이얼로그를 열면(문서 저장 → 폴더 만들기 확인)
 * 내용이 조용히 교체돼서, 호출부가 전역 스토어를 포기하고 오버레이를 손으로 만들어야 했다.
 * 그렇게 만든 오버레이는 Escape·포커스 트랩·aria 가 전부 빠진다 — 그래서 스택이 필요하다.
 */
interface DialogState {
  stack: DialogEntry[];
  openDialog: (content: ReactNode, options?: DialogOptions) => number;
  /** id 를 주면 그 다이얼로그만, 생략하면 맨 위 하나를 닫는다. */
  closeDialog: (id?: number) => void;
  closeAll: () => void;
}

let nextDialogId = 0;

export const useDialogStore = create<DialogState>((set) => ({
  stack: [],
  openDialog: (content, options = {}) => {
    const id = ++nextDialogId;
    // 닫을 때 스택에서 빼 언마운트한다. 남겨두면 다시 열었을 때 이전 입력·선택이 그대로 살아난다.
    set((state) => ({ stack: [...state.stack, { id, content, options }] }));
    return id;
  },
  closeDialog: (id) =>
    set((state) => ({
      stack: id === undefined ? state.stack.slice(0, -1) : state.stack.filter((it) => it.id !== id),
    })),
  closeAll: () => set({ stack: [] }),
}));

// Exposed simple dialog trigger
export const dialog = {
  open: (content: ReactNode, options?: DialogOptions) =>
    useDialogStore.getState().openDialog(content, options),
  close: (id?: number) => useDialogStore.getState().closeDialog(id),
  closeAll: () => useDialogStore.getState().closeAll(),
};

// Compound Components
export const Dialog = ({ children, className }: { children: ReactNode; className?: string }) => {
  return <div className={`flex w-full flex-col ${className || ''}`}>{children}</div>;
};

Dialog.Header = function DialogHeader({
  children,
  className,
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <div
      className={`flex flex-col space-y-1.5 px-6 py-4 text-center sm:text-left ${className || ''}`}
    >
      <h2 className="text-lg leading-none font-semibold tracking-tight">{children}</h2>
    </div>
  );
};

Dialog.Body = function DialogBody({
  children,
  className,
}: {
  children: ReactNode;
  className?: string;
}) {
  return <div className={`overflow-y-auto p-6 ${className || ''}`}>{children}</div>;
};

Dialog.Footer = function DialogFooter({
  children,
  className,
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <div
      className={`flex flex-col-reverse px-6 py-4 sm:flex-row sm:justify-end sm:space-x-2 ${className || ''}`}
    >
      {children}
    </div>
  );
};

/**
 * 스택 한 칸. 네이티브 `<dialog>` 라 top-layer·포커스 트랩·Escape 를 브라우저가 맡는다.
 * 나중에 showModal 한 쪽이 위에 쌓이고, Escape 는 맨 위 하나만 닫는다.
 */
function DialogLayer({ entry }: { entry: DialogEntry }) {
  const closeDialog = useDialogStore((state) => state.closeDialog);
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialogEl = dialogRef.current;
    // 이미 열려 있으면 다시 열지 않는다 — showModal 은 열린 dialog 에 부르면 예외를 던지고,
    // StrictMode 의 개발 모드 effect 재실행이 정확히 그 상황을 만든다.
    if (dialogEl && !dialogEl.open) dialogEl.showModal();

    // 정리에서 close() 를 부르지 않는다. close 이벤트는 큐에 실려 나중에 도착하는데,
    // StrictMode 가 정리 직후 effect 를 다시 돌리면 그 이벤트가 "방금 다시 연" 다이얼로그를
    // 닫아 버린다. 진짜 언마운트 때는 DOM 에서 빠지면서 브라우저가 top-layer 에서도 빼 준다.
  }, []);

  const requestClose = () => closeDialog(entry.id);
  const { fullscreen, className } = entry.options;

  return (
    <dialog
      ref={dialogRef}
      onClose={requestClose}
      onClick={(e) => {
        if (e.target === dialogRef.current) requestClose();
      }}
      className={
        fullscreen
          ? // 뷰포트 중앙 한 점에서 확장돼 화면 전체를 채운다 — transform-origin 이 기본값(center)이라
            // inset-0 박스 자체의 중심이 곧 화면 중심이다. tailwindcss-animate 류 플러그인이 없어
            // animate-dialog-expand(globals.css) 를 직접 정의해 쓴다.
            // 그래프(우주 배경)는 다크 표면 예외라 stage-video(순검정)를 그대로 재사용한다 —
            // GraphView 캔버스의 backgroundColor(#0b0e14)와 이어붙어 프레임 경계가 안 보인다.
            `animate-dialog-expand fixed inset-0 z-(--z-modal) h-screen w-screen max-w-none max-h-none rounded-none bg-(--color-stage-video) p-0 text-(--color-stage-on-dark) shadow-(--shadow-modal) backdrop:bg-(--color-scrim) ${className || ''}`
          : `open:animate-in open:fade-in-0 open:zoom-in-95 fixed top-[50%] left-[50%] z-(--z-modal) w-full max-w-lg translate-x-[-50%] translate-y-[-50%] rounded-(--radius-lg) bg-(--color-bg-primary) p-0 text-(--color-text-primary) shadow-(--shadow-modal) duration-200 backdrop:bg-(--color-scrim) ${className || ''}`
      }
      style={{ margin: 0 }}
    >
      <div
        className={
          fullscreen
            ? 'relative flex h-full flex-col overflow-hidden'
            : 'relative flex max-h-[85vh] flex-col overflow-y-auto'
        }
      >
        {entry.content}
        <button
          type="button"
          onClick={requestClose}
          className={
            fullscreen
              ? // 그래프 캔버스는 배경이 어두워서 다이얼로그 기본(잉크색) 아이콘이 묻힌다 —
                // 회의 스테이지와 같은 "어두운 표면 위" 토큰으로 대비를 확보한다
                'bg-(--color-stage-overlay) text-(--color-stage-on-dark) absolute top-4 right-4 rounded-sm p-1.5 opacity-70 transition-opacity hover:opacity-100 focus:ring-2 focus:ring-(--color-stage-on-dark) focus:outline-none disabled:pointer-events-none'
              : 'absolute top-4 right-4 rounded-sm opacity-70 ring-offset-(--color-bg-primary) transition-opacity hover:opacity-100 focus:ring-2 focus:ring-(--color-border) focus:ring-offset-2 focus:outline-none disabled:pointer-events-none'
          }
        >
          <X className="h-4 w-4" />
          <span className="sr-only">닫기</span>
        </button>
      </div>
    </dialog>
  );
}

// Render this once in your layout (e.g. app/layout.tsx)
export function DialogContainer() {
  const stack = useDialogStore((state) => state.stack);

  return (
    <>
      {stack.map((entry) => (
        <DialogLayer key={entry.id} entry={entry} />
      ))}
    </>
  );
}
