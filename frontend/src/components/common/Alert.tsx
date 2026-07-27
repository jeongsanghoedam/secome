import { AlertCircle, CheckCircle, Info, AlertTriangle } from 'lucide-react';
import { ReactNode } from 'react';

interface AlertProps {
  children: ReactNode;
  variant?: 'info' | 'success' | 'warning' | 'error';
  title?: string;
  className?: string;
}

export function Alert({ children, variant = 'info', title, className = '' }: AlertProps) {
  const base =
    'relative w-full rounded-md p-4 [&>svg~*]:pl-7 [&>svg+div]:translate-y-[-3px] [&>svg]:absolute [&>svg]:left-4 [&>svg]:top-4';

  const variants = {
    info: {
      wrapper: 'bg-[var(--color-bg-callout,#F0F0EF)] text-[var(--color-text-primary)]',
      icon: <Info className="h-4 w-4 text-(--color-text-secondary)" />,
    },
    success: {
      wrapper: 'bg-[var(--color-tag-green-bg)] text-[var(--color-tag-green)]',
      icon: <CheckCircle className="h-4 w-4 text-(--color-tag-green)" />,
    },
    warning: {
      wrapper: 'bg-[var(--color-tag-yellow-bg)] text-[var(--color-tag-yellow)]',
      icon: <AlertTriangle className="h-4 w-4 text-(--color-tag-yellow)" />,
    },
    error: {
      wrapper: 'bg-[var(--color-tag-red-bg)] text-[var(--color-tag-red)]',
      icon: <AlertCircle className="h-4 w-4 text-(--color-tag-red)" />,
    },
  };

  return (
    <div className={`${base} ${variants[variant].wrapper} ${className}`} role="alert">
      {variants[variant].icon}
      {title && <h5 className="mb-1 leading-none font-medium tracking-tight">{title}</h5>}
      <div className="text-sm text-(--color-text-secondary) [&_p]:leading-relaxed">{children}</div>
    </div>
  );
}
