'use client';

import { useEffect, useState } from 'react';

export default function MSWProvider({
  children,
}: {
  children: React.ReactNode;
}) {
  const [mswReady, setMswReady] = useState(false);

  useEffect(() => {
    const mswEnabled =
      process.env.NEXT_PUBLIC_MSW !== undefined
        ? process.env.NEXT_PUBLIC_MSW === 'true'
        : process.env.NODE_ENV === 'development';

    if (mswEnabled) {
      const initMsw = async () => {
        const { worker } = await import('@/mocks/browser');
        await worker.start({ onUnhandledRequest: 'bypass' });
        setMswReady(true);
      };
      initMsw();
    } else {
      setMswReady(true);
    }
  }, []);

  if (!mswReady) {
    return null; // Wait until MSW is ready before rendering the app to avoid race conditions
  }

  return <>{children}</>;
}
