import { Settings } from 'lucide-react';

export default function SidebarFooter() {
  return (
    <div className="flex items-center gap-2 border-t border-border px-3 py-2">
      <div className="relative shrink-0">
        <div className="flex h-8 w-8 items-center justify-center rounded-full bg-gray-900 text-white text-sm font-bold">
          JH
        </div>
        {/* Status Dot */}
        <div className="absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full border-2 border-bg-secondary bg-success" />
      </div>

      <div className="flex grow flex-col items-start overflow-hidden">
        <span className="truncate w-full text-[12px] font-semibold text-text-primary">
          JaeHyeon Woo
        </span>
        <span className="truncate w-full text-[8px] font-medium text-text-secondary">
          dnwogus4260@naver.com
        </span>
      </div>

      <button className="shrink-0 rounded-md p-1.5 text-text-secondary hover:bg-bg-hover hover:text-text-primary transition-colors">
        <Settings size={18} />
      </button>
    </div>
  );
}
