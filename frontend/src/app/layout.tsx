import type { Metadata } from 'next';

import { DialogContainer, ToastContainer } from '@/components/common';
import MSWProvider from '@/components/MSWProvider';
import TanstackQueryLayout from '@/layouts/TanstackQueryLayout';

import './globals.css';

export const metadata: Metadata = {
  title: 'SeCoMe',
  description: '문서 기반 협업 도구 서비스',
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="ko">
      <body className="antialiased">
        <MSWProvider>
          <TanstackQueryLayout>
            {children}
            <DialogContainer />
            <ToastContainer />
          </TanstackQueryLayout>
        </MSWProvider>
      </body>
    </html>
  );
}
