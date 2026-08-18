'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, toast } from '@/components/common';
import { CHATROOMS_QUERY_KEY } from '@/hooks/useChatRooms';
import { PROJECTS_QUERY_KEY } from '@/hooks/useProjects';
import { api, ApiError } from '@/lib/api';

/** POST /projects/join 응답(ProjectMemberResponse) 중 여기서 쓰는 것 */
interface JoinProjectResponse {
  projectId: number;
}

const JOIN_ERROR_MESSAGES: Record<string, string> = {
  PROJECT_008: '유효하지 않은 초대 코드입니다.',
  PROJECT_002: '이미 이 프로젝트의 멤버입니다.',
  PROJECT_003: '프로젝트 정원(10명)이 초과되었습니다.',
};

interface JoinProjectFormProps {
  onBack: () => void;
  /** 있으면 성공 후 처리를 호출자가 맡는다(다이얼로그 닫기 등) — CreateProjectForm 과 같은 계약 */
  onSuccess?: (projectId: number) => void;
}

export default function JoinProjectForm({ onBack, onSuccess }: JoinProjectFormProps) {
  const [inviteCode, setInviteCode] = useState('');
  const router = useRouter();
  const queryClient = useQueryClient();

  const { mutate: joinProject, isPending: joining } = useMutation({
    mutationFn: (code: string) =>
      api.post<JoinProjectResponse>('/api/projects/join', { inviteCode: code }),
    onSuccess: async (joined) => {
      // 사이드바 프로젝트 목록이 새 프로젝트를 알게 한다
      await queryClient.invalidateQueries({ queryKey: PROJECTS_QUERY_KEY });
      // 참가하면 그 프로젝트의 채팅방이 내 목록에 생긴다 — 60초 폴링을 기다리지 않는다
      queryClient.invalidateQueries({ queryKey: CHATROOMS_QUERY_KEY });
      // 이제 내가 멤버다 — 멤버 목록(헤더 아바타 스택)도 낡았다
      queryClient.invalidateQueries({ queryKey: ['project', String(joined.projectId), 'members'] });
      toast.success('프로젝트에 참가했습니다.');
      if (onSuccess) {
        onSuccess(joined.projectId);
        return;
      }
      router.push(`/projects/${joined.projectId}/dashboard`);
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(JOIN_ERROR_MESSAGES[code] ?? '프로젝트 참가에 실패했습니다.');
    },
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!inviteCode.trim()) {
      toast.error('초대 코드를 입력해주세요.');
      return;
    }
    joinProject(inviteCode.trim());
  };

  return (
    <div className="flex w-full flex-col text-left">
      <h1 className="text-text-primary mb-2 text-center text-2xl font-bold">프로젝트 참가하기</h1>
      <p className="text-text-secondary mb-8 text-center text-sm">
        전달받은 8자리 초대 코드를 입력하여 프로젝트에 합류하세요.
      </p>

      <form onSubmit={handleSubmit} className="mx-auto flex w-full max-w-md flex-col gap-6">
        <div className="flex flex-col gap-1.5">
          <label htmlFor="inviteCode" className="text-text-primary text-sm font-medium">
            초대 코드 <span className="text-error">*</span>
          </label>
          <input
            id="inviteCode"
            type="text"
            value={inviteCode}
            onChange={(e) => setInviteCode(e.target.value.toUpperCase())}
            placeholder="예: AB3D9F2K"
            maxLength={8}
            autoComplete="off"
            className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted rounded-sm border px-3 py-2 font-mono text-sm tracking-widest uppercase focus:outline-none"
            required
            disabled={joining}
          />
        </div>

        <div className="mt-4 flex w-full gap-2">
          <Button type="button" variant="secondary" onClick={onBack} className="w-1/3">
            뒤로
          </Button>
          <Button type="submit" isLoading={joining} className="w-2/3">
            프로젝트 참가
          </Button>
        </div>
      </form>
    </div>
  );
}
