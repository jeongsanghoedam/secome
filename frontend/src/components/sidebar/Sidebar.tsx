import SidebarBody from './SidebarBody';
import SidebarFooter from './SidebarFooter';
import SidebarHeader from './SidebarHeader';

export default function Sidebar() {
  return (
    <aside className="bg-bg-secondary border-border flex h-screen w-64 flex-col border-r">
      <SidebarHeader />
      <SidebarBody />
      <SidebarFooter />
    </aside>
  );
}
