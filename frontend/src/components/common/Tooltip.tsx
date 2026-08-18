import { ReactNode } from 'react';

interface TooltipProps {
  children: ReactNode;
  content: string;
  position?: 'top' | 'bottom' | 'left' | 'right';
  className?: string;
}

export function Tooltip({
  children,
  content,
  position = 'top',
  className = 'inline-block',
}: TooltipProps) {
  const posClasses = {
    top: 'bottom-[calc(100%+8px)] left-1/2 -translate-x-1/2 group-hover:translate-y-0 translate-y-1',
    bottom:
      'top-[calc(100%+8px)] left-1/2 -translate-x-1/2 group-hover:translate-y-0 -translate-y-1',
    left: 'right-[calc(100%+8px)] top-1/2 -translate-y-1/2 group-hover:translate-x-0 translate-x-1',
    right:
      'left-[calc(100%+8px)] top-1/2 -translate-y-1/2 group-hover:translate-x-0 -translate-x-1',
  };

  return (
    <div className={`group relative ${className}`}>
      {children}
      <div
        className={`pointer-events-none absolute z-(--z-tooltip,100) opacity-0 transition-all duration-200 group-hover:opacity-100 ${posClasses[position]}`}
      >
        {/* 툴팁은 다크 표면 예외 — 이 위에서만 text-white 허용 */}
        <div className="bg-bg-tooltip scale-95 rounded-sm px-2 py-1 text-xs whitespace-nowrap text-white shadow-(--shadow-dropdown) transition-transform duration-200 group-hover:scale-100">
          {content}
        </div>
      </div>
    </div>
  );
}
