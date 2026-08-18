'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { User, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { isEmailSearchable, MemberSearchResult, useMemberSearch } from '@/hooks/useMemberSearch';
import { useProjectMembers } from '@/hooks/useProjectMembers';
import { api, ApiError } from '@/lib/api';

const MAX_PROJECT_MEMBERS = 10;
// suggestion 으로 불러올 유저 수. 드롭다운에 스크롤 없이 전부 보이는 크기로 유지한다
const SUGGESTION_LIMIT = 5;

// 백엔드 예외 코드 → 사용자 안내 문구
const INVITE_ERROR_MESSAGES: Record<string, string> = {
  PROJECT_001: '프로젝트 리더만 멤버를 초대할 수 있습니다.',
  PROJECT_002: '이미 프로젝트에 속한 멤버가 포함되어 있습니다.',
  PROJECT_003: `프로젝트 인원은 최대 ${MAX_PROJECT_MEMBERS}명까지입니다.`,
};

export function AddMemberDialog({ projectId }: { projectId: string }) {
  const queryClient = useQueryClient();
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [focusedIndex, setFocusedIndex] = useState(0);
  const [selected, setSelected] = useState<MemberSearchResult[]>([]);

  const { data: members = [] } = useProjectMembers(projectId);
  const { data: searched = [], isSuccess } = useMemberSearch(query, SUGGESTION_LIMIT);

  // 이미 프로젝트원이거나 이미 선택한 유저는 suggestion 에서 뺀다
  const suggestions = useMemo(() => {
    const excluded = new Set([
      ...members.map((m) => m.memberId),
      ...selected.map((s) => s.memberId),
    ]);
    return searched.filter((user) => !excluded.has(user.memberId));
  }, [searched, members, selected]);

  // 목록이 바뀌면 포커스는 항상 첫번째 유저로 돌아간다
  useEffect(() => setFocusedIndex(0), [suggestions]);

  const showDropdown = open && isEmailSearchable(query.trim());
  const remaining = MAX_PROJECT_MEMBERS - members.length - selected.length;

  const { mutate: inviteMembers, isPending: loading } = useMutation({
    // 선택된 전원을 한 번의 요청으로 보낸다. 하나라도 실패하면 서버가 전체를 거부한다
    mutationFn: (users: MemberSearchResult[]) =>
      api.post(`/api/projects/${projectId}/members`, {
        memberIds: users.map((user) => user.memberId),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['project', projectId, 'members'] });
      // 사이드바 헤더가 보여주는 memberCount 는 프로젝트 상세에서 온다
      queryClient.invalidateQueries({ queryKey: ['projects', String(projectId)] });
      toast.success('멤버를 초대했습니다.');
      dialog.close();
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(INVITE_ERROR_MESSAGES[code] ?? '멤버 초대에 실패했습니다.');
    },
  });

  const selectUser = (user: MemberSearchResult) => {
    if (remaining <= 0) {
      toast.error(`프로젝트 인원은 최대 ${MAX_PROJECT_MEMBERS}명까지입니다.`);
      return;
    }
    setSelected((prev) => [...prev, user]);
    setQuery('');
    setOpen(false);
  };

  const removeUser = (memberId: number) => {
    setSelected((prev) => prev.filter((user) => user.memberId !== memberId));
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Enter') {
      // 입력 필드의 Enter 는 폼 제출이 아니라 suggestion 선택으로만 쓴다
      e.preventDefault();
      if (showDropdown && suggestions.length > 0) selectUser(suggestions[focusedIndex]);
      return;
    }
    if (!showDropdown || suggestions.length === 0) return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setFocusedIndex((i) => (i + 1) % suggestions.length);
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setFocusedIndex((i) => (i - 1 + suggestions.length) % suggestions.length);
    } else if (e.key === 'Escape') {
      // 다이얼로그까지 닫히지 않도록 드롭다운만 닫는다
      e.preventDefault();
      e.stopPropagation();
      setOpen(false);
    }
  };

  const handleInvite = (e: React.FormEvent) => {
    e.preventDefault();
    if (selected.length === 0) {
      toast.error('초대할 멤버를 선택해주세요.');
      return;
    }
    inviteMembers(selected);
  };

  return (
    <Dialog className="min-h-140">
      <Dialog.Header>멤버 초대</Dialog.Header>
      <Dialog.Body className="flex-1">
        <form id="add-member-form" onSubmit={handleInvite} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <label htmlFor="member-search-input" className="text-text-primary text-sm font-medium">
              이메일로 검색
            </label>
            <div className="relative">
              <input
                id="member-search-input"
                role="combobox"
                aria-expanded={showDropdown}
                aria-controls="member-suggestions"
                autoComplete="off"
                placeholder="초대할 멤버의 이메일 입력"
                value={query}
                onChange={(e) => {
                  setQuery(e.target.value);
                  setOpen(true);
                }}
                onFocus={() => setOpen(true)}
                onBlur={() => setOpen(false)}
                onKeyDown={handleKeyDown}
                className="border-border text-text-primary placeholder:text-text-muted focus:border-text-primary w-full rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
              {showDropdown && (
                <ul
                  id="member-suggestions"
                  role="listbox"
                  // input 의 blur 로 드롭다운이 사라지기 전에 클릭이 동작하도록 mousedown 을 막는다
                  onMouseDown={(e) => e.preventDefault()}
                  className="border-border bg-bg-primary shadow-card absolute inset-x-0 top-full z-10 mt-1 rounded-md border"
                >
                  {suggestions.length === 0 ? (
                    <li className="text-text-muted p-3 text-sm">
                      {isSuccess ? '검색 결과가 없습니다.' : '검색 중...'}
                    </li>
                  ) : (
                    suggestions.map((user, i) => (
                      <li
                        key={user.memberId}
                        role="option"
                        aria-selected={i === focusedIndex}
                        onMouseEnter={() => setFocusedIndex(i)}
                        onClick={() => selectUser(user)}
                        className={`flex cursor-pointer items-center gap-3 p-2 ${
                          i === focusedIndex ? 'bg-bg-hover' : ''
                        }`}
                      >
                        <div className="bg-bg-secondary text-text-primary flex h-8 w-8 shrink-0 items-center justify-center rounded-full">
                          {user.profileImageUrl ? (
                            <img
                              src={user.profileImageUrl}
                              alt=""
                              className="h-full w-full rounded-full object-cover"
                            />
                          ) : (
                            <User size={14} />
                          )}
                        </div>
                        <span className="text-text-primary text-sm">
                          {user.name || '이름 없음'}
                        </span>
                        <span className="text-text-muted ml-auto text-xs">{user.email}</span>
                      </li>
                    ))
                  )}
                </ul>
              )}
            </div>
          </div>

          {selected.length > 0 && (
            <div className="flex flex-col gap-2">
              {selected.map((user) => (
                <div
                  key={user.memberId}
                  className="bg-bg-secondary flex items-center gap-3 rounded-md p-3"
                >
                  <div className="bg-bg-tertiary text-text-primary flex h-10 w-10 shrink-0 items-center justify-center rounded-full">
                    {user.profileImageUrl ? (
                      <img
                        src={user.profileImageUrl}
                        alt=""
                        className="h-full w-full rounded-full object-cover"
                      />
                    ) : (
                      <User size={16} />
                    )}
                  </div>
                  <div className="flex min-w-0 flex-col">
                    <span className="text-text-primary truncate text-sm font-medium">
                      {user.name || '이름 없음'}
                    </span>
                    <span className="text-text-secondary truncate text-xs">{user.email}</span>
                  </div>
                  <button
                    type="button"
                    aria-label={`${user.name || user.email} 선택 해제`}
                    onClick={() => removeUser(user.memberId)}
                    className="text-text-secondary hover:text-text-primary ml-auto shrink-0"
                  >
                    <X size={16} />
                  </button>
                </div>
              ))}
            </div>
          )}

          <p className={`text-xs ${remaining <= 0 ? 'text-error' : 'text-text-secondary'}`}>
            {remaining <= 0
              ? `프로젝트 인원은 최대 ${MAX_PROJECT_MEMBERS}명까지입니다.`
              : `${remaining}명 더 초대할 수 있습니다.`}
          </p>
        </form>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button
          type="submit"
          form="add-member-form"
          isLoading={loading}
          disabled={selected.length === 0}
        >
          {selected.length > 0 ? `${selected.length}명 초대하기` : '초대하기'}
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
