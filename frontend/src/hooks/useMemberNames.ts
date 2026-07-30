'use client';

import { useMemo } from 'react';

import { useProjectMembers } from '@/hooks/useProjectMembers';

/**
 * memberId 문자열 → 표시 이름. identity 가 memberId 라 senderId 를 그대로 넘길 수 있다.
 * 접속자 조회가 아니라 프로젝트 멤버를 쓴다 — 퇴장한 사람의 과거 메시지도 이름이 필요하다.
 */
export function useMemberNames(projectId: string | undefined) {
  const { data: members = [] } = useProjectMembers(projectId);

  return useMemo(() => {
    const nameById = new Map<string, string>();
    for (const member of members) {
      nameById.set(String(member.memberId), member.nickname ?? member.name);
    }
    return (memberId: string) => nameById.get(memberId) ?? `참가자 ${memberId}`;
  }, [members]);
}
