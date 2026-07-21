import SidebarBody from './SidebarBody';
import SidebarFooter from './SidebarFooter';
import SidebarHeader from './SidebarHeader';

export default function Sidebar() {
  return (
    <aside className="flex h-screen w-64 flex-col bg-bg-secondary border-r border-border">
      <SidebarHeader />
      <SidebarBody />
      <SidebarFooter />
    </aside>
  );
}
