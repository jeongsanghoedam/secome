'use client';

import { useMutation } from '@tanstack/react-query';
import { Plus, UserPlus } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Button, dialog, Tooltip } from '@/components/common';
import { useProjectMembers } from '@/hooks/useProjectMembers';
import { api } from '@/lib/api';

import { AddMemberDialog } from './components/AddMemberDialog';
import { CreateMeetingDialog } from './components/CreateMeetingDialog';

export default function DashboardPage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const { data: members = [] } = useProjectMembers(projectId);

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

  return (
    <main className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card w-full max-w-md rounded-md p-8 text-center">
        <h1 className="text-text-primary mb-6 text-2xl font-bold">Dashboard</h1>

        {members.length > 0 && (
          <div className="mb-8 flex justify-center -space-x-3">
            {members.map((member) => (
              <Tooltip key={member.memberId} content={`${member.nickname || member.name} (${member.email})`} position="top">
                <div className="border-bg-primary bg-bg-secondary text-text-primary flex h-10 w-10 shrink-0 cursor-default items-center justify-center rounded-full border-2 text-sm font-bold shadow-sm transition-transform hover:z-10 hover:scale-110">
                  {member.profileImageUrl ? (
                    <img src={member.profileImageUrl} alt={member.nickname || member.name} className="h-full w-full rounded-full object-cover" />
                  ) : (
                    (member.nickname || member.name).charAt(0).toUpperCase()
                  )}
                </div>
              </Tooltip>
            ))}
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

        <Tooltip
          content="프로젝트에 새로운 팀원을 초대합니다"
          position="left"
          className="mb-6 block w-full"
        >
          <Button onClick={handleAddMember} variant="secondary" className="flex w-full gap-2">
            <UserPlus size={16} /> 멤버 추가하기
          </Button>
        </Tooltip>

        <Button
          onClick={handleLogout}
          variant="danger"
          className="border-error text-error hover:bg-error/10 w-full border bg-transparent"
        >
          Logout
        </Button>
      </div>
    </main>
  );
}
