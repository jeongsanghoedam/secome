import { ReactNode } from "react";

interface BadgeProps {
  children: ReactNode;
  variant?: "default" | "success" | "warning" | "error" | "outline";
  className?: string;
}

export function Badge({ children, variant = "default", className = "" }: BadgeProps) {
  const base = "inline-flex items-center rounded-full px-[var(--spacing-2)] py-[2px] text-xs font-medium transition-colors focus:outline-none";
  const variants = {
    default: "bg-[var(--color-bg-secondary)] text-[var(--color-text-primary)]",
    success: "bg-[var(--color-tag-green-bg)] text-[var(--color-tag-green)]",
    warning: "bg-[var(--color-tag-yellow-bg)] text-[var(--color-tag-yellow)]",
    error: "bg-[var(--color-tag-red-bg)] text-[var(--color-tag-red)]",
    outline: "text-[var(--color-text-primary)] border border-[var(--color-border)] bg-transparent",
  };

  return (
    <div className={`${base} ${variants[variant]} ${className}`}>
      {children}
    </div>
  );
}
