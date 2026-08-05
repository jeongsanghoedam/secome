'use client';

import { User } from 'lucide-react';
import { useEffect, useMemo, useRef, useState } from 'react';

import { Tooltip } from '@/components/common';
import { ProjectMember, useProjectMembers } from '@/hooks/useProjectMembers';

/** 헤더가 좁아 겹침 스택은 이만큼만 펼치고 나머지는 +N 으로 접는다. */
const MAX_VISIBLE = 5;

function MemberAvatar({ member, size = 'h-7 w-7' }: { member: ProjectMember; size?: string }) {
  const displayName = member.name || member.email || '이름 없음';
  return (
    <div
      className={`border-bg-primary bg-bg-tertiary relative flex ${size} items-center justify-center rounded-full border-2`}
    >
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
  );
}

/**
 * 전역 헤더의 프로젝트 멤버 프로필 스택. 5명까지 펼치고 나머지는 +N 으로 접는데,
 * +N 을 누르면 전체 멤버 목록이 드롭다운으로 열린다.
 */
export default function ProjectMemberStack({ projectId }: { projectId: string }) {
  // 온라인 점을 보여주는 유일한 화면 — 프레즌스 폴링은 여기서만 켠다
  const { data: members = [] } = useProjectMembers(projectId, { live: true });
  const [isOpen, setIsOpen] = useState(false);

  // 접속자를 앞에 세운다 — 5명만 펼치므로 "지금 누가 있나"가 먼저 보여야 한다.
  // 2차 키를 memberId 로 고정해, 5초 폴링마다 같은 상태 안에서 순서가 흔들리지 않게 한다.
  const ordered = useMemo(
    () =>
      [...members].sort(
        (a, b) => Number(b.online) - Number(a.online) || a.memberId - b.memberId,
      ),
    [members],
  );
  const rootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!isOpen) return;
    const onMouseDown = (e: MouseEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setIsOpen(false);
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsOpen(false);
    };
    document.addEventListener('mousedown', onMouseDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onMouseDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [isOpen]);

  if (members.length === 0) return null;

  const visible = ordered.slice(0, MAX_VISIBLE);
  const overflow = ordered.length - visible.length;

  return (
    <div ref={rootRef} className="relative">
      <div className="flex items-center -space-x-2">
        {visible.map((member) => {
          const displayName = member.name || member.email || '이름 없음';
          return (
            <Tooltip
              key={member.memberId}
              content={`${displayName} · ${member.online ? '온라인' : '오프라인'}`}
              position="bottom"
            >
              <div className="transition-transform hover:z-10 hover:scale-110">
                <MemberAvatar member={member} />
              </div>
            </Tooltip>
          );
        })}
        {overflow > 0 && (
          <button
            type="button"
            onClick={() => setIsOpen((prev) => !prev)}
            aria-expanded={isOpen}
            aria-label={`멤버 ${overflow}명 더 보기`}
            className="border-bg-primary bg-bg-tertiary text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 items-center justify-center rounded-full border-2 text-xs transition-colors hover:z-10"
          >
            +{overflow}
          </button>
        )}
      </div>

      {/* 접힌 멤버까지 포함한 전체 목록 */}
      {isOpen && (
        <div className="border-border bg-bg-primary shadow-dropdown absolute top-full right-0 z-50 mt-2 max-h-80 w-56 overflow-y-auto rounded-md border py-1">
          {ordered.map((member) => {
            const displayName = member.name || member.email || '이름 없음';
            return (
              <div key={member.memberId} className="flex items-center gap-2.5 px-3 py-1.5">
                <MemberAvatar member={member} />
                <span className="text-text-primary min-w-0 flex-1 truncate text-sm">
                  {displayName}
                </span>
                <span
                  className={`shrink-0 text-xs ${member.online ? 'text-success' : 'text-text-muted'}`}
                >
                  {member.online ? '온라인' : '오프라인'}
                </span>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
