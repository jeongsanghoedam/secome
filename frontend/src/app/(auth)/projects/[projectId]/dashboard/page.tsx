'use client';

import { useMutation } from '@tanstack/react-query';
import { Key, Plus, UserPlus } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Button, dialog, Tooltip } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { api } from '@/lib/api';

import { AddMemberDialog } from './components/AddMemberDialog';
import { CreateMeetingDialog } from './components/CreateMeetingDialog';
import { InviteCodeDialog } from './components/InviteCodeDialog';

export default function DashboardPage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();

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
    // 플랫: 카드 없이 흰 바디 중앙 컬럼. min-h-screen 이 아니라 h-full — 헤더 높이만큼의 유령 스크롤 방지.
    <div className="flex h-full items-center justify-center p-6">
      <GlobalHeaderPortal slot="left">
        <h1 className="text-h3 truncate font-semibold">대시보드</h1>
      </GlobalHeaderPortal>

      <div className="w-full max-w-md text-center">
        {/* 멤버 프로필 스택은 전역 헤더로 옮겨졌다 (ProjectMemberStack) */}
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
    </div>
  );
}
