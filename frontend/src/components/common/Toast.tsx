"use client";

import { AlertCircle, CheckCircle, Info, X } from "lucide-react";
import { useEffect } from "react";
import { create } from "zustand";

export type ToastVariant = "info" | "success" | "error";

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
  addToast: (message, variant = "info") => {
    const id = Math.random().toString(36).substring(2, 9);
    set((state) => ({ toasts: [...state.toasts, { id, message, variant }] }));
  },
  removeToast: (id) =>
    set((state) => ({ toasts: state.toasts.filter((t) => t.id !== id) })),
}));

// Exposed simple toast trigger
export const toast = {
  info: (msg: string) => useToastStore.getState().addToast(msg, "info"),
  success: (msg: string) => useToastStore.getState().addToast(msg, "success"),
  error: (msg: string) => useToastStore.getState().addToast(msg, "error"),
};

function ToastMessage({ toast, onRemove }: { toast: ToastItem; onRemove: () => void }) {
  useEffect(() => {
    const timer = setTimeout(onRemove, 3000);
    return () => clearTimeout(timer);
  }, [onRemove]);

  const variants = {
    info: { icon: <Info className="text-[var(--color-text-primary)]" size={20} /> },
    success: { icon: <CheckCircle className="text-[var(--color-success)]" size={20} /> },
    error: { icon: <AlertCircle className="text-[var(--color-error)]" size={20} /> },
  };

  return (
    <div className="pointer-events-auto flex w-full min-w-[300px] max-w-sm items-center justify-between overflow-hidden rounded-[var(--radius-md)] bg-[var(--color-bg-primary)] p-[var(--spacing-4)] shadow-[var(--shadow-dropdown)] animate-fade-slide">
      <div className="flex items-center gap-[var(--spacing-3)]">
        {variants[toast.variant || "info"].icon}
        <span className="text-[14px] font-medium text-[var(--color-text-primary)]">{toast.message}</span>
      </div>
      <button 
        onClick={onRemove} 
        className="inline-flex shrink-0 items-center justify-center rounded-md text-[var(--color-text-secondary)] opacity-50 transition-opacity hover:text-[var(--color-text-primary)] hover:opacity-100 focus:outline-none focus:ring-2 focus:ring-[var(--color-border)] focus:ring-offset-2"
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
    <div className="pointer-events-none fixed bottom-[var(--spacing-6)] right-[var(--spacing-6)] z-[var(--z-toast,300)] flex flex-col gap-[var(--spacing-3)]">
      {toasts.map((t) => (
        <ToastMessage key={t.id} toast={t} onRemove={() => removeToast(t.id)} />
      ))}
    </div>
  );
}
