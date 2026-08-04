import { ReactNode } from 'react';

interface BadgeProps {
  children: ReactNode;
  variant?: 'default' | 'success' | 'warning' | 'error' | 'outline';
  className?: string;
}

export function Badge({ children, variant = 'default', className = '' }: BadgeProps) {
  const base =
    'inline-flex items-center rounded-full px-2 py-[2px] text-xs font-medium transition-colors focus:outline-none';
  const variants = {
    default: 'bg-bg-secondary text-text-primary',
    success: 'bg-tag-green-bg text-tag-green',
    warning: 'bg-tag-yellow-bg text-tag-yellow',
    error: 'bg-tag-red-bg text-tag-red',
    outline: 'text-text-primary border-border border bg-transparent',
  };

  return <div className={`${base} ${variants[variant]} ${className}`}>{children}</div>;
}
