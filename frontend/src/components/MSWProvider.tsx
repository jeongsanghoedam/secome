'use client';

import { useEffect, useState } from 'react';

export default function MSWProvider({
  children,
}: {
  children: React.ReactNode;
}) {
  const [mswReady, setMswReady] = useState(false);

  useEffect(() => {
    if (process.env.NODE_ENV === 'development') {
      const initMsw = async () => {
        const { worker } = await import('@/mocks/browser');
        // Start the worker. Don't log unhandled requests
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
