import { ChevronDown } from 'lucide-react';

export default function SidebarHeader() {
  return (
    <div className="flex h-16 items-center px-2 border-b border-border">
      <button className="flex w-full items-center justify-between rounded-md px-2 py-1 hover:bg-bg-hover transition-colors">
        <div className="flex items-center gap-3">
          <div className="flex h-8 w-8 items-center justify-center rounded-md bg-[#F4E1A1]">
            {/* Mocking the dog image from the design */}
            <span className="text-xl leading-none">🦊</span>
          </div>
          <span className="text-[15px] font-bold text-text-primary">SeCoMe</span>
        </div>
        <ChevronDown size={16} className="text-text-secondary" />
      </button>
    </div>
  );
}
