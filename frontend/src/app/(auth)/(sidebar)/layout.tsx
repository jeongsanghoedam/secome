import Sidebar from '@/components/sidebar/Sidebar';

export default function SidebarLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <div className="flex min-h-screen bg-bg-tertiary">
      {/* Sidebar - Fixed to the left */}
      <div className="fixed inset-y-0 left-0 z-50">
        <Sidebar />
      </div>
      
      {/* Main Content - Takes remaining space next to the 256px(w-64) sidebar */}
      <div className="flex grow flex-col pl-64">
        <main className="grow">
          {children}
        </main>
      </div>
    </div>
  );
}
