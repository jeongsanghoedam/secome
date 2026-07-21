import { Megaphone, ChartPie, FileText, Volume2, MessageCircle } from 'lucide-react';

import SidebarGroup from './SidebarGroup';
import SidebarItem from './SidebarItem';

export default function SidebarBody() {
  return (
    <div className="flex-1 flex flex-col gap-2 overflow-y-auto px-2 py-3 custom-scrollbar">
      <div className='flex flex-col gap-1'>
        <SidebarItem icon={Megaphone} label="Notice" iconColor="text-error" />
        <SidebarItem icon={ChartPie} label="Dashboard" iconColor="text-accent" />
        <SidebarItem icon={FileText} label="Documents" iconColor="text-warning" />
      </div>

      <SidebarGroup label="MEETINGS">
        <SidebarItem icon={Volume2} label="Spec Meeting" isSubItem />
        <SidebarItem icon={Volume2} label="Data Structure Meeting" isSubItem />
        <SidebarItem icon={Volume2} label="Design Meeting" isSubItem />
      </SidebarGroup>

      <SidebarGroup label="CHATS">
        <SidebarItem icon={MessageCircle} label="Backend" badge={9} isSubItem />
        <SidebarItem icon={MessageCircle} label="Frontend" badge={9} isSubItem />
        <SidebarItem icon={MessageCircle} label="AI" isSubItem />
        <SidebarItem icon={MessageCircle} label="Design" badge={9} isSubItem />
      </SidebarGroup>
    </div>
  );
}
