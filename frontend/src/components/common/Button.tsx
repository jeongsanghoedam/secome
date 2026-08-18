import { ButtonHTMLAttributes, ReactNode } from 'react';

import { Loader } from './Loader';

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  children?: ReactNode;
  variant?: 'primary' | 'secondary' | 'danger' | 'ghost' | 'outline';
  size?: 'default' | 'sm' | 'lg' | 'icon';
  isLoading?: boolean;
}

export function Button({
  children,
  variant = 'primary',
  size = 'default',
  isLoading,
  className = '',
  disabled,
  ...props
}: ButtonProps) {
  const baseClass =
    'inline-flex items-center justify-center whitespace-nowrap rounded-[var(--radius-sm)] text-sm font-medium transition-[var(--transition-fast)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--color-border)] focus-visible:ring-offset-2 ring-offset-[var(--color-bg-primary)] disabled:pointer-events-none disabled:opacity-50';

  const variants = {
    primary: 'bg-[var(--color-btn-primary)] text-[var(--color-btn-primary-text)] hover:opacity-90',
    secondary:
      'bg-[var(--color-btn-secondary)] text-[var(--color-btn-secondary-text)] hover:bg-[var(--color-btn-secondary-hover)]',
    danger: 'bg-[var(--color-btn-danger)] text-[var(--color-btn-danger-text)] hover:opacity-90',
    ghost:
      'bg-transparent text-[var(--color-text-secondary)] hover:bg-[var(--color-btn-ghost-hover)] hover:text-[var(--color-text-primary)]',
    outline:
      'border border-[var(--color-btn-outline)] bg-transparent text-[var(--color-text-primary)] hover:bg-[var(--color-btn-secondary-hover)]',
  };

  const sizes = {
    default: 'h-9 px-4 py-2',
    sm: 'h-8 px-3 text-xs',
    lg: 'h-10 px-8',
    icon: 'h-9 w-9',
  };

  return (
    <button
      className={`${baseClass} ${variants[variant]} ${sizes[size]} ${className}`}
      disabled={disabled || isLoading}
      {...props}
    >
      {isLoading && <Loader className="mr-2 h-4 w-4" />}
      {children}
    </button>
  );
}
