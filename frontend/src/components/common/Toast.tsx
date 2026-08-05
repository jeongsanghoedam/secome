'use client';

import { AlertCircle, CheckCircle, Info, X } from 'lucide-react';
import Link from 'next/link';
import { useEffect, useRef } from 'react';
import { create } from 'zustand';

import { useDialogStore } from './Dialog';

export type ToastVariant = 'info' | 'success' | 'error';

/** 화면에 한 번에 유지하는 최대 개수. 넘으면 가장 오래된 것을 밀어낸다 */
const MAX_TOASTS = 5;
/** 기본 표시 시간. 오류는 읽는 데 더 걸려서 길게 잡는다 */
const DEFAULT_DURATION_MS = 3000;
const ERROR_DURATION_MS = 6000;

export interface ToastOptions {
  /** 같은 id 로 다시 띄우면 교체된다 — 반복 동작이 토스트를 쌓지 않게 한다 */
  id?: string;
  /** 표시 시간(ms). 생략하면 오류는 6초, 그 밖에는 3초 */
  duration?: number;
  /** 결과 화면으로 보내는 링크. actionLabel 과 함께 쓴다 */
  href?: string;
  actionLabel?: string;
}

interface ToastItem extends ToastOptions {
  id: string;
  message: string;
  variant: ToastVariant;
}

interface ToastStore {
  toasts: ToastItem[];
  addToast: (message: string, variant?: ToastVariant, options?: ToastOptions) => void;
  removeToast: (id: string) => void;
}

// Ponytail: Leverage existing zustand dependency for minimal global state
export const useToastStore = create<ToastStore>((set) => ({
  toasts: [],
  addToast: (message, variant = 'info', options = {}) => {
    const id = options.id ?? Math.random().toString(36).substring(2, 9);
    const item: ToastItem = { ...options, id, message, variant };
    set((state) => {
      // 같은 id 는 교체하고, 총량은 MAX_TOASTS 로 자른다(오래된 것부터 밀려난다)
      const kept = state.toasts.filter((t) => t.id !== id);
      return { toasts: [...kept, item].slice(-MAX_TOASTS) };
    });
  },
  removeToast: (id) => set((state) => ({ toasts: state.toasts.filter((t) => t.id !== id) })),
}));

// Exposed simple toast trigger
export const toast = {
  info: (msg: string, options?: ToastOptions) =>
    useToastStore.getState().addToast(msg, 'info', options),
  success: (msg: string, options?: ToastOptions) =>
    useToastStore.getState().addToast(msg, 'success', options),
  error: (msg: string, options?: ToastOptions) =>
    useToastStore.getState().addToast(msg, 'error', options),
};

function ToastMessage({ toast, onRemove }: { toast: ToastItem; onRemove: () => void }) {
  const duration =
    toast.duration ?? (toast.variant === 'error' ? ERROR_DURATION_MS : DEFAULT_DURATION_MS);

  useEffect(() => {
    const timer = setTimeout(onRemove, duration);
    return () => clearTimeout(timer);
  }, [onRemove, duration]);

  const variants = {
    info: { icon: <Info className="text-(--color-text-primary)" size={20} /> },
    success: { icon: <CheckCircle className="text-(--color-success)" size={20} /> },
    error: { icon: <AlertCircle className="text-(--color-error)" size={20} /> },
  };

  return (
    <div className="animate-fade-slide pointer-events-auto flex w-full max-w-sm min-w-75 items-center justify-between gap-3 overflow-hidden rounded-(--radius-md) bg-(--color-bg-primary) p-4 shadow-(--shadow-dropdown)">
      <div className="flex min-w-0 items-center gap-3">
        {variants[toast.variant].icon}
        <span className="text-sm font-medium text-(--color-text-primary)">{toast.message}</span>
      </div>
      <div className="flex shrink-0 items-center gap-2">
        {toast.href && (
          <Link
            href={toast.href}
            onClick={onRemove}
            className="text-sm font-medium text-(--color-text-primary) underline underline-offset-2"
          >
            {toast.actionLabel ?? '보기'}
          </Link>
        )}
        <button
          onClick={onRemove}
          aria-label="알림 닫기"
          className="inline-flex shrink-0 items-center justify-center rounded-(--radius-md) text-(--color-text-secondary) opacity-50 transition-opacity hover:text-(--color-text-primary) hover:opacity-100 focus:ring-2 focus:ring-(--color-border) focus:ring-offset-2 focus:outline-none"
        >
          <X size={16} />
        </button>
      </div>
    </div>
  );
}

// Render this once in your layout (e.g. app/layout.tsx)
export function ToastContainer() {
  const toasts = useToastStore((s) => s.toasts);
  const removeToast = useToastStore((s) => s.removeToast);
  // 다이얼로그는 showModal 로 브라우저 top layer 에 그려져서 일반 레이어의 z-index 로는
  // 절대 위에 올 수 없다(--z-toast 300 vs --z-modal 200 비교는 애초에 일어나지 않는다).
  // 그래서 토스트 컨테이너도 popover 로 top layer 에 올리고, 토스트가 생기거나
  // 다이얼로그가 열릴 때마다 다시 열어 "나중에 연 것이 위" 규칙으로 항상 위에 둔다.
  const dialogCount = useDialogStore((s) => s.stack.length);
  const popoverRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const el = popoverRef.current;
    if (!el || typeof el.showPopover !== 'function') return; // 미지원 브라우저 — 평범한 fixed 로 동작
    try {
      el.hidePopover();
    } catch {
      // 이미 닫혀 있으면 던진다 — 무시
    }
    if (toasts.length === 0) return;
    try {
      el.showPopover();
    } catch {
      // DOM 연결 전 등 — 다음 변화에서 다시 시도된다
    }
  }, [toasts.length, dialogCount]);

  return (
    // popover UA 기본값(중앙 정렬·테두리·배경)을 원래 모습으로 되돌리는 클래스가 필수다
    <div
      ref={popoverRef}
      popover="manual"
      className="pointer-events-none fixed inset-auto right-6 bottom-6 z-300 m-0 flex flex-col gap-3 overflow-visible border-0 bg-transparent p-0"
    >
      {toasts.map((t) => (
        <ToastMessage key={t.id} toast={t} onRemove={() => removeToast(t.id)} />
      ))}
    </div>
  );
}
