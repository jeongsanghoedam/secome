'use client';

import { AlertCircle, CheckCircle, Info, X } from 'lucide-react';
import { useEffect } from 'react';
import { create } from 'zustand';

export type ToastVariant = 'info' | 'success' | 'error';

interface ToastItem {
  id: string;
  message: string;
  variant?: ToastVariant;
}

interface ToastStore {
  toasts: ToastItem[];
  addToast: (message: string, variant?: ToastVariant) => void;
  removeToast: (id: string) => void;
}

// Ponytail: Leverage existing zustand dependency for minimal global state
export const useToastStore = create<ToastStore>((set) => ({
  toasts: [],
  addToast: (message, variant = 'info') => {
    const id = Math.random().toString(36).substring(2, 9);
    set((state) => ({ toasts: [...state.toasts, { id, message, variant }] }));
  },
  removeToast: (id) => set((state) => ({ toasts: state.toasts.filter((t) => t.id !== id) })),
}));

// Exposed simple toast trigger
export const toast = {
  info: (msg: string) => useToastStore.getState().addToast(msg, 'info'),
  success: (msg: string) => useToastStore.getState().addToast(msg, 'success'),
  error: (msg: string) => useToastStore.getState().addToast(msg, 'error'),
};

function ToastMessage({ toast, onRemove }: { toast: ToastItem; onRemove: () => void }) {
  useEffect(() => {
    const timer = setTimeout(onRemove, 3000);
    return () => clearTimeout(timer);
  }, [onRemove]);

  const variants = {
    info: { icon: <Info className="text-(--color-text-primary)" size={20} /> },
    success: { icon: <CheckCircle className="text-(--color-success)" size={20} /> },
    error: { icon: <AlertCircle className="text-(--color-error)" size={20} /> },
  };

  return (
    <div className="animate-fade-slide pointer-events-auto flex w-full max-w-sm min-w-75 items-center justify-between overflow-hidden rounded-(--radius-md) bg-(--color-bg-primary) p-4 shadow-(--shadow-dropdown)">
      <div className="flex items-center gap-3">
        {variants[toast.variant || 'info'].icon}
        <span className="text-[14px] font-medium text-(--color-text-primary)">{toast.message}</span>
      </div>
      <button
        onClick={onRemove}
        className="inline-flex shrink-0 items-center justify-center rounded-(--radius-md) text-(--color-text-secondary) opacity-50 transition-opacity hover:text-(--color-text-primary) hover:opacity-100 focus:ring-2 focus:ring-(--color-border) focus:ring-offset-2 focus:outline-none"
      >
        <X size={16} />
      </button>
    </div>
  );
}

// Render this once in your layout (e.g. app/layout.tsx)
export function ToastContainer() {
  const toasts = useToastStore((s) => s.toasts);
  const removeToast = useToastStore((s) => s.removeToast);

  return (
    <div className="pointer-events-none fixed right-6 bottom-6 z-300 flex flex-col gap-3">
      {toasts.map((t) => (
        <ToastMessage key={t.id} toast={t} onRemove={() => removeToast(t.id)} />
      ))}
    </div>
  );
}
