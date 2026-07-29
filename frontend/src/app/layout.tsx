import type { Metadata } from 'next';
import { Geist, Geist_Mono } from 'next/font/google';

import { DialogContainer, ToastContainer } from '@/components/common';
import MSWProvider from '@/components/MSWProvider';
import TanstackQueryLayout from '@/layouts/TanstackQueryLayout';

import './globals.css';

const geistSans = Geist({
  variable: '--font-geist-sans',
  subsets: ['latin'],
});

const geistMono = Geist_Mono({
  variable: '--font-geist-mono',
  subsets: ['latin'],
});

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
      <body className={`${geistSans.variable} ${geistMono.variable} antialiased`}>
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
