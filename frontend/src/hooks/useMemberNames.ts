'use client';

import { useMemo } from 'react';

import { useProjectMembers } from '@/hooks/useProjectMembers';

/**
 * memberId 문자열 → 표시 이름. identity 가 memberId 라 senderId 를 그대로 넘길 수 있다.
 * 접속자 조회가 아니라 프로젝트 멤버를 쓴다 — 퇴장한 사람의 과거 메시지도 이름이 필요하다.
 *
 * 폴백이 두 단계다: 멤버는 찾았지만 프로필이 없으면 '이름 없음'(코드베이스 공통 패턴),
 * 프로젝트 멤버 목록에 아예 없으면 '참가자 N'.
 */
export function useMemberNames(projectId: string | undefined) {
  const { data: members = [] } = useProjectMembers(projectId);

  return useMemo(() => {
    const nameById = new Map<string, string>();
    for (const member of members) {
      // ?? 가 아니라 || — 빈 문자열도 이름이 없는 것으로 본다
      nameById.set(String(member.memberId), member.name || member.email || '이름 없음');
    }
    return (memberId: string) => nameById.get(memberId) ?? `참가자 ${memberId}`;
  }, [members]);
}
