import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';

import { api } from '@/lib/api';

export interface MemberSearchResult {
  memberId: number;
  email: string;
  name: string | null;
  profileImageUrl: string | null;
}

// 백엔드가 숫자만으로 된 경로(/api/members/123)는 memberId 단건 조회로 라우팅하므로,
// 숫자가 아닌 문자가 하나 이상 있어야 이메일 검색으로 요청할 수 있다.
export const isEmailSearchable = (query: string) => /\D/.test(query);

/** 이메일 부분 일치로 유저를 검색한다. 입력값은 내부에서 디바운싱된다. */
export const useMemberSearch = (query: string, limit = 10, debounceMs = 300) => {
  const trimmed = query.trim();
  const [debounced, setDebounced] = useState(trimmed);

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(trimmed), debounceMs);
    return () => clearTimeout(timer);
  }, [trimmed, debounceMs]);

  return useQuery({
    queryKey: ['members', 'search', debounced, limit],
    queryFn: async () => {
      const data = await api.get<MemberSearchResult[]>(
        `/api/members/${encodeURIComponent(debounced)}?limit=${limit}`,
      );
      return Array.isArray(data) ? data : [];
    },
    enabled: isEmailSearchable(debounced),
    // 타이핑 중 이전 결과를 유지해 목록 깜빡임을 막는다
    placeholderData: keepPreviousData,
    staleTime: 30_000,
  });
};
