import { Loader2 } from "lucide-react";

interface LoaderProps {
  size?: number | string;
  className?: string;
  label?: string;
}

export function Loader({ size = 24, className = "", label }: LoaderProps) {
  // If label is provided, render a centered block loader
  if (label) {
    return (
      <div className={`flex flex-col items-center justify-center gap-3 ${className}`}>
        <Loader2 size={size} className="animate-spin text-[var(--color-text-primary)]" />
        <span className="text-sm font-medium text-[var(--color-text-primary)]">{label}</span>
      </div>
    );
  }
  
  // Otherwise, render an inline spinner
  return <Loader2 size={size} className={`animate-spin ${className}`} />;
}
