'use client';

import { X } from 'lucide-react';
import { ReactNode, useEffect, useRef } from 'react';
import { create } from 'zustand';

export interface DialogOptions {
  className?: string;
}

interface DialogState {
  isOpen: boolean;
  content: ReactNode | null;
  options: DialogOptions;
  openDialog: (content: ReactNode, options?: DialogOptions) => void;
  closeDialog: () => void;
}

export const useDialogStore = create<DialogState>((set) => ({
  isOpen: false,
  content: null,
  options: {},
  openDialog: (content, options = {}) => set({ isOpen: true, content, options }),
  // content 도 함께 비워서 닫힌 다이얼로그를 언마운트한다. 남겨두면 다시 열었을 때
  // 이전 입력·선택 상태가 그대로 살아난다.
  closeDialog: () => set({ isOpen: false, content: null }),
}));

// Exposed simple dialog trigger
export const dialog = {
  open: (content: ReactNode, options?: DialogOptions) =>
    useDialogStore.getState().openDialog(content, options),
  close: () => useDialogStore.getState().closeDialog(),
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

// Render this once in your layout (e.g. app/layout.tsx)
export function DialogContainer() {
  const { isOpen, content, options, closeDialog } = useDialogStore();
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialogEl = dialogRef.current;
    if (!dialogEl) return;

    if (isOpen) {
      if (!dialogEl.open) dialogEl.showModal();
    } else {
      if (dialogEl.open) dialogEl.close();
    }
  }, [isOpen]);

  const handleBackdropClick = (e: React.MouseEvent<HTMLDialogElement>) => {
    if (e.target === dialogRef.current) {
      closeDialog();
    }
  };

  return (
    <dialog
      ref={dialogRef}
      onClose={closeDialog}
      onClick={handleBackdropClick}
      className={`open:animate-in open:fade-in-0 open:zoom-in-95 fixed top-[50%] left-[50%] z-(--z-modal) w-full max-w-lg translate-x-[-50%] translate-y-[-50%] rounded-(--radius-lg) bg-(--color-bg-primary) p-0 text-(--color-text-primary) shadow-(--shadow-modal) duration-200 backdrop:bg-black/40 ${options.className || ''}`}
      style={{ margin: 0 }}
    >
      <div className="relative flex max-h-[85vh] flex-col overflow-y-auto">
        {content}
        <button
          type="button"
          onClick={() => dialog.close()}
          className="absolute top-4 right-4 rounded-sm opacity-70 ring-offset-(--color-bg-primary) transition-opacity hover:opacity-100 focus:ring-2 focus:ring-(--color-border) focus:ring-offset-2 focus:outline-none disabled:pointer-events-none"
        >
          <X className="h-4 w-4" />
          <span className="sr-only">닫기</span>
        </button>
      </div>
    </dialog>
  );
}
