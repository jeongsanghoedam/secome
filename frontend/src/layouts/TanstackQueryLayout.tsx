'use client';

import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';

interface Props {
  children: React.ReactNode;
}

export default function TanstackQueryLayout({ children }: Props) {
  const [queryClient] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            /**
             * 여럿이 함께 쓰는 도구라 화면은 대체로 낡아 있다 — 팀원이 만든 회의·문서는
             * 내 화면에 저절로 오지 않는다. 탭으로 돌아오는 순간과 네트워크가 붙는 순간을
             * 갱신 지점으로 삼아, 주기 폴링 없이도 "보는 화면은 최신"을 만든다.
             *
             * staleTime 이 없으면 이 두 트리거가 탭 전환마다 전체 재요청으로 번진다.
             * 30초는 개별 쿼리들(useFolderSearch·useMemberSearch)이 이미 쓰던 값이다.
             */
            refetchOnWindowFocus: true,
            refetchOnReconnect: true,
            staleTime: 30_000,
            retryOnMount: true,
            retry: false,
          },
        },
      }),
  );

  return (
    <QueryClientProvider client={queryClient}>
      {children}
      {/* <ReactQueryDevtools initialIsOpen={false} /> */}
    </QueryClientProvider>
  );
}
