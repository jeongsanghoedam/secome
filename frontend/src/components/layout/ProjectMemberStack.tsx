'use client';

import { User } from 'lucide-react';

import { Tooltip } from '@/components/common';
import { useProjectMembers } from '@/hooks/useProjectMembers';

/** 헤더가 좁아 겹침 스택은 이만큼만 펼치고 나머지는 +N 으로 접는다. */
const MAX_VISIBLE = 5;

/** 전역 헤더의 프로젝트 멤버 프로필 스택. 점 색으로 온라인(초록)/오프라인(회색)을 보여준다. */
export default function ProjectMemberStack({ projectId }: { projectId: string }) {
  const { data: members = [] } = useProjectMembers(projectId);

  if (members.length === 0) return null;

  const visible = members.slice(0, MAX_VISIBLE);
  const overflow = members.length - visible.length;

  return (
    <div className="flex items-center -space-x-2">
      {visible.map((member) => {
        const displayName = member.name || member.email || '이름 없음';
        return (
          <Tooltip
            key={member.memberId}
            content={`${displayName} · ${member.online ? '온라인' : '오프라인'}`}
            position="bottom"
          >
            <div className="border-bg-primary bg-bg-tertiary relative flex h-7 w-7 items-center justify-center rounded-full border-2 transition-transform hover:z-10 hover:scale-110">
              {member.profileImageUrl ? (
                // eslint-disable-next-line @next/next/no-img-element -- 외부 프로필 URL, 기존 아바타들과 동일
                <img
                  src={member.profileImageUrl}
                  alt={displayName}
                  className="h-full w-full rounded-full object-cover"
                />
              ) : (
                <User size={12} className="text-text-secondary" />
              )}
              {/* 오프라인은 점 대신 어두운 오버레이로 구분한다 (WS 연결 스냅샷, 30초 주기 갱신) */}
              {!member.online && <span className="bg-scrim absolute inset-0 rounded-full" />}
            </div>
          </Tooltip>
        );
      })}
      {overflow > 0 && (
        <span className="border-bg-primary bg-bg-tertiary text-text-secondary flex h-7 w-7 items-center justify-center rounded-full border-2 text-xs">
          +{overflow}
        </span>
      )}
    </div>
  );
}
