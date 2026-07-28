import { cookies } from 'next/headers';
import { redirect } from 'next/navigation';

import { ClientSidebarLayout } from './ClientSidebarLayout';

export default async function AuthLayout({ children }: { children: React.ReactNode }) {
  const cookieStore = await cookies();
  const token = cookieStore.get('accessToken')?.value;

  if (!token) {
    redirect('/login');
  }

  return <ClientSidebarLayout>{children}</ClientSidebarLayout>;
}
