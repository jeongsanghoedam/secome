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
      wrapper: 'bg-bg-callout text-text-primary',
      icon: <Info className="text-text-secondary h-4 w-4" />,
    },
    success: {
      wrapper: 'bg-tag-green-bg text-tag-green',
      icon: <CheckCircle className="text-tag-green h-4 w-4" />,
    },
    warning: {
      wrapper: 'bg-tag-yellow-bg text-tag-yellow',
      icon: <AlertTriangle className="text-tag-yellow h-4 w-4" />,
    },
    error: {
      wrapper: 'bg-tag-red-bg text-tag-red',
      icon: <AlertCircle className="text-tag-red h-4 w-4" />,
    },
  };

  return (
    <div className={`${base} ${variants[variant].wrapper} ${className}`} role="alert">
      {variants[variant].icon}
      {title && <h5 className="mb-1 leading-none font-medium tracking-tight">{title}</h5>}
      <div className="text-text-secondary text-sm [&_p]:leading-relaxed">{children}</div>
    </div>
  );
}
