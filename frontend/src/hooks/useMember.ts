import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export interface Member {
  memberId: number;
  email: string;
  name: string;
  nickname?: string;
  profileImageUrl?: string;
  createdAt: string;
}

// 쿠키에서 accessToken을 읽고 JWT payload를 디코딩하여 sub (memberId)를 추출하는 유틸리티
function getMemberIdFromToken(): number | null {
  if (typeof document === 'undefined') return null;

  const tokenRow = document.cookie.split('; ').find((row) => row.startsWith('accessToken='));

  if (!tokenRow) return null;

  const token = tokenRow.split('=')[1];
  if (!token) return null;

  try {
    const base64Url = token.split('.')[1];
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
    const jsonPayload = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join(''),
    );

    const payload = JSON.parse(jsonPayload);
    // JWT payload의 'sub' 필드에 memberId가 들어있다고 가정
    if (payload.sub) {
      return Number(payload.sub);
    }
  } catch (error) {
    console.error('Failed to parse accessToken', error);
  }

  return null;
}

// 특정 memberId의 공개 프로필을 조회한다. id가 없으면(아직 로딩 전 등) 요청하지 않는다.
export const useMember = (id: number | undefined) => {
  return useQuery({
    queryKey: ['member', id],
    queryFn: async () => {
      return await api.get<Member>(`/api/members/${id}`);
    },
    enabled: !!id,
  });
};

// 로그인 토큰(accessToken)에서 추출한 내 프로필을 조회한다.
export const useCurrentMember = () => {
  const tokenMemberId = getMemberIdFromToken();
  return useMember(tokenMemberId ?? undefined);
};
