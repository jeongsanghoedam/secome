'use client';

import { useMutation } from '@tanstack/react-query';
import { Key, Plus, User, UserPlus } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Button, dialog, Tooltip } from '@/components/common';
import { useProjectMembers } from '@/hooks/useProjectMembers';
import { api } from '@/lib/api';

import { AddMemberDialog } from './components/AddMemberDialog';
import { CreateMeetingDialog } from './components/CreateMeetingDialog';
import { InviteCodeDialog } from './components/InviteCodeDialog';

export default function DashboardPage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const { data: members = [], isLoading: membersLoading } = useProjectMembers(projectId);

  const { mutate: logout } = useMutation({
    mutationFn: () => api.post('/api/auth/logout'),
    onSettled: () => {
      document.cookie = 'accessToken=; Max-Age=0; path=/';
      router.push('/login');
    },
  });

  const handleLogout = () => {
    logout();
  };

  const handleCreateMeeting = () => {
    dialog.open(<CreateMeetingDialog projectId={projectId} onSuccess={() => router.refresh()} />);
  };

  const handleAddMember = () => {
    dialog.open(<AddMemberDialog projectId={projectId} />);
  };

  const handleInviteCode = () => {
    dialog.open(<InviteCodeDialog projectId={projectId} />);
  };

  return (
    <main className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card w-full max-w-md rounded-md p-8 text-center">
        <h1 className="text-text-primary mb-8 text-2xl font-bold">대시보드</h1>

        {/* 도착 전에는 자리 표시 아바타로 "불러오는 중"을 보여준다 — 뒤늦게 나타나면 화면이 덜컹인다 */}
        {membersLoading && (
          <div className="mb-8 flex justify-center -space-x-3">
            {[0, 1, 2].map((i) => (
              <div
                key={i}
                className="border-bg-primary bg-bg-active h-10 w-10 shrink-0 animate-pulse rounded-full border-2"
              />
            ))}
          </div>
        )}
        {members.length > 0 && (
          <div className="mb-8 flex justify-center -space-x-3">
            {members.map((member) => {
              const displayName = member.name || member.email || '이름 없음';
              const tooltipContent = member.email
                ? `${displayName} (${member.email})`
                : displayName;

              return (
                <Tooltip key={member.memberId} content={tooltipContent} position="top">
                  <div className="border-bg-primary bg-bg-secondary text-text-primary flex h-10 w-10 shrink-0 cursor-default items-center justify-center rounded-full border-2 text-sm font-bold shadow-sm transition-transform hover:z-10 hover:scale-110">
                    {member.profileImageUrl ? (
                      <img
                        src={member.profileImageUrl}
                        alt={displayName}
                        className="h-full w-full rounded-full object-cover"
                      />
                    ) : (
                      <User size={16} />
                    )}
                  </div>
                </Tooltip>
              );
            })}
          </div>
        )}

        <Tooltip
          content="새로운 음성/화상 회의를 개설합니다"
          position="top"
          className="mb-3 block w-full"
        >
          <Button onClick={handleCreateMeeting} className="flex w-full gap-2">
            <Plus size={16} /> 회의 만들기
          </Button>
        </Tooltip>

        <div className="mb-6 flex w-full gap-2">
          <Tooltip
            content="프로젝트에 새로운 팀원을 초대합니다"
            position="bottom"
            className="block flex-1"
          >
            <Button
              onClick={handleAddMember}
              variant="secondary"
              className="flex w-full gap-2 px-0 text-sm"
            >
              <UserPlus size={16} /> 멤버 초대
            </Button>
          </Tooltip>

          <Tooltip
            content="초대 코드를 확인하고 재발급합니다"
            position="bottom"
            className="block flex-1"
          >
            <Button
              onClick={handleInviteCode}
              variant="secondary"
              className="flex w-full gap-2 px-0 text-sm"
            >
              <Key size={16} /> 초대 코드
            </Button>
          </Tooltip>
        </div>

        <Button
          onClick={handleLogout}
          variant="danger"
          className="border-error text-error hover:bg-error/10 w-full border bg-transparent"
        >
          로그아웃
        </Button>
      </div>
    </main>
  );
}
