'use client';

import { useQueryClient } from '@tanstack/react-query';
import { LogOut, RefreshCw, Settings, User } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useEffect, useRef, useState } from 'react';

import { toast } from '@/components/common/Toast';
import { useCurrentMember, type Member } from '@/hooks/useMember';
import { API_BASE_PATH, api } from '@/lib/api';
import {
  REISSUE_PATH,
  accessTokenCookieValue,
  accessTokenRemainingSeconds,
  readAccessTokenCookie,
} from '@/lib/auth';

export default function SidebarFooter() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { data: member, isLoading } = useCurrentMember();
  const [isReissuing, setIsReissuing] = useState(false);
  const [isMenuOpen, setIsMenuOpen] = useState(false);
  const menuRootRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!isMenuOpen) return;
    const onMouseDown = (event: MouseEvent) => {
      if (!menuRootRef.current?.contains(event.target as Node)) setIsMenuOpen(false);
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setIsMenuOpen(false);
    };
    document.addEventListener('mousedown', onMouseDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onMouseDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [isMenuOpen]);

  const handleLogout = async () => {
    setIsMenuOpen(false);
    // 서버 실패와 무관하게 이 브라우저의 세션은 끝낸다 — 토큰을 들고 남는 편이 더 나쁘다.
    try {
      await api.post('/api/auth/logout');
    } catch {
      // 무시
    }
    document.cookie = 'accessToken=; Max-Age=0; path=/';
    // 같은 브라우저에서 다른 계정으로 로그인했을 때 이전 계정의 프로젝트·문서 캐시가 비치지 않게 한다
    queryClient.clear();
    router.push('/login');
  };

  /**
   * [테스트용] AT 만료 → RT 재발급 → 원요청 재시도 경로를 손으로 태운다.
   *
   * 리이슈 엔드포인트를 직접 부르지 않는다. 그러면 정작 검증하고 싶은
   * api.ts 의 401 인터셉터를 건너뛰기 때문이다. 대신 AT 를 일부러 무효화해
   * 실제 401 을 유발하고, 인터셉터가 복구하는지를 본다.
   */
  const handleReissueTest = async () => {
    if (!member || isReissuing) return;

    setIsMenuOpen(false);
    setIsReissuing(true);
    try {
      const before = accessTokenRemainingSeconds(readAccessTokenCookie());

      // RT 가 살아있는지 먼저 확인한다. AT 를 망가뜨린 뒤 리이슈가 실패하면
      // api.ts 가 곧바로 재로그인으로 보내버리므로, 여기서 끊어야 안전하다.
      const probe = await fetch(`${API_BASE_PATH}${REISSUE_PATH}`, { method: 'POST' });
      if (!probe.ok) {
        toast.error(`리이슈 거부 (${probe.status}) — RT 쿠키가 없거나 만료됐습니다`);
        return;
      }

      // 백엔드가 확실히 401 을 주도록 AT 를 무효 토큰으로 덮는다.
      document.cookie = accessTokenCookieValue('invalid.for.test', 60);
      await api.get<Member>(`/api/members/${member.memberId}`);

      const after = accessTokenRemainingSeconds(readAccessTokenCookie());
      toast.success(`401 → 재발급 → 재시도 성공 (AT 잔여 ${before ?? '?'}s → ${after ?? '?'}s)`);
    } catch (error) {
      toast.error(
        `재발급 경로 실패: ${error instanceof Error ? error.message : '알 수 없는 오류'}`,
      );
    } finally {
      setIsReissuing(false);
    }
  };

  if (isLoading) {
    return (
      <div className="border-border flex items-center gap-2 border-t px-3 py-2 opacity-50">
        <div className="bg-bg-active h-8 w-8 animate-pulse rounded-full" />
        <div className="flex grow flex-col gap-1">
          <div className="bg-bg-active h-3 w-16 animate-pulse rounded" />
          <div className="bg-bg-active h-2 w-24 animate-pulse rounded" />
        </div>
      </div>
    );
  }

  if (!member) {
    return null;
  }

  const displayName = member.name || member.email || '이름 없음';

  return (
    <div className="border-border flex items-center gap-2 border-t px-3 py-2">
      <div className="relative shrink-0">
        {/* 아바타 폴백은 앱 공통 패턴(AddMemberDialog 등)과 같은 톤 — 사다리 04 + 잉크 아이콘 */}
        <div className="bg-bg-active text-text-primary flex h-8 w-8 items-center justify-center overflow-hidden rounded-full text-sm font-bold">
          {member.profileImageUrl ? (
            <img
              src={member.profileImageUrl}
              alt={displayName}
              className="h-full w-full object-cover"
            />
          ) : (
            <User size={16} />
          )}
        </div>
        {/* Status Dot */}
        <div className="border-bg-secondary bg-success absolute right-0 bottom-0 h-2.5 w-2.5 rounded-full border-2" />
      </div>

      <div className="flex grow flex-col items-start overflow-hidden">
        <span className="text-text-primary w-full truncate text-sm font-semibold">
          {displayName}
        </span>
        <span className="text-text-secondary w-full truncate text-xs font-medium">
          {member.email}
        </span>
      </div>

      <div ref={menuRootRef} className="relative shrink-0">
        <button
          type="button"
          onClick={() => setIsMenuOpen((prev) => !prev)}
          disabled={isReissuing}
          title="설정"
          aria-label="설정 메뉴"
          aria-expanded={isMenuOpen}
          className="text-text-secondary hover:bg-bg-hover hover:text-text-primary rounded-md p-1.5 transition-colors disabled:opacity-50"
        >
          {isReissuing ? (
            <RefreshCw size={18} className="animate-spin" />
          ) : (
            // 메뉴가 열려 있는 동안 살짝 돌려 "열림"을 아이콘 자체로 알린다
            <Settings
              size={18}
              className={`transition-transform duration-200 ${isMenuOpen ? 'rotate-45' : ''}`}
            />
          )}
        </button>

        {/* 사이드바 최하단이라 위로 펼친다 */}
        {isMenuOpen && (
          <div className="bg-bg-primary border-border shadow-dropdown absolute right-0 bottom-full z-50 mb-2 w-44 rounded-md border py-1">
            <button
              type="button"
              onClick={handleLogout}
              className="text-error hover:bg-bg-hover flex w-full items-center gap-2 px-3 py-1.5 text-sm transition-colors"
            >
              <LogOut size={14} /> 로그아웃
            </button>
            {/* [테스트용] 원래 설정 버튼에 얹혀 있던 토큰 재발급 검증 — 메뉴 항목으로 옮겨 유지한다. */}
            <button
              type="button"
              onClick={handleReissueTest}
              title="[테스트] AT 무효화 → RT 재발급 → 원요청 재시도"
              className="text-text-secondary hover:bg-bg-hover flex w-full items-center gap-2 px-3 py-1.5 text-xs transition-colors"
            >
              <RefreshCw size={14} /> [테스트] 토큰 재발급
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
