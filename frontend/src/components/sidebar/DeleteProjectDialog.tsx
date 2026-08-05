'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { AlertCircle } from 'lucide-react';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, dialog, Dialog, toast } from '@/components/common';
import { CHATROOMS_QUERY_KEY } from '@/hooks/useChatRooms';
import { MEETINGS_QUERY_KEY } from '@/hooks/useMeetings';
import { PROJECTS_QUERY_KEY, type MyProject } from '@/hooks/useProjects';
import { api, ApiError } from '@/lib/api';

interface DeleteProjectDialogProps {
  projectId: number;
  projectName: string;
}

export function DeleteProjectDialog({ projectId, projectName }: DeleteProjectDialogProps) {
  const [confirmName, setConfirmName] = useState('');
  const router = useRouter();
  const queryClient = useQueryClient();

  const { mutate: deleteProject, isPending } = useMutation({
    mutationFn: () => api.delete(`/api/projects/${projectId}`),
    onSuccess: async () => {
      toast.success('프로젝트가 영구적으로 삭제되었습니다.');

      // 죽은 프로젝트의 캐시를 걷어낸다 — 남겨두면 같은 id 로 재가입했을 때
      // 옛 트리·문서·멤버가 캐시에서 되살아난다.
      queryClient.removeQueries({ queryKey: ['project', String(projectId)] });
      queryClient.removeQueries({ queryKey: ['projects', String(projectId)] });
      queryClient.removeQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
      // 프로젝트가 사라지면 그 채팅방도 목록에서 빠진다
      queryClient.invalidateQueries({ queryKey: CHATROOMS_QUERY_KEY });

      // 이동 목적지는 **서버가 준 최신 목록**으로 정한다. 예전에는 무효화 전 캐시를 읽어,
      // 캐시가 비어 있으면(하드 새로고침 직후) 다른 프로젝트가 있어도 온보딩으로 보냈다.
      await queryClient.invalidateQueries({ queryKey: PROJECTS_QUERY_KEY });
      const remaining =
        queryClient
          .getQueryData<MyProject[]>(PROJECTS_QUERY_KEY)
          ?.filter((project) => project.projectId !== projectId) ?? [];

      dialog.close();
      router.push(
        remaining.length > 0 ? `/projects/${remaining[0].projectId}/dashboard` : '/onboarding',
      );
    },
    onError: (error: ApiError) => {
      const code = error.code;
      if (code === 'PROJECT_001') {
        toast.error('요청자가 리더가 아닙니다. 리더만 프로젝트를 삭제할 수 있습니다.');
      } else if (code === 'COMMON_004') {
        toast.error('존재하지 않는 프로젝트입니다.');
      } else {
        toast.error(error.message || '프로젝트 삭제에 실패했습니다.');
      }
      dialog.close();
    },
  });

  const isMatch = confirmName === projectName;

  return (
    <>
      <Dialog.Header>현재 프로젝트 삭제</Dialog.Header>
      <Dialog.Body>
        <div className="flex flex-col gap-4">
          <div className="bg-bg-callout flex items-start gap-3 rounded-md p-4 text-sm">
            <AlertCircle size={18} className="text-error mt-0.5 shrink-0" />
            <div className="text-text-primary">
              <p className="text-error mb-1 font-semibold">이 작업은 되돌릴 수 없습니다.</p>
              <p className="text-text-secondary leading-relaxed">
                프로젝트와 소속 멤버십이 <strong>영구 삭제</strong>되며 복구할 수 없습니다. 단, 해당
                프로젝트의 회의 및 문서 데이터는 이번 삭제에 포함되지 않습니다.
              </p>
            </div>
          </div>

          <div className="mt-2 flex flex-col gap-2">
            <label className="text-text-primary text-sm font-medium">
              삭제를 확인하려면 프로젝트 이름(<strong>{projectName}</strong>)을 정확히 입력하세요.
            </label>
            <input
              type="text"
              value={confirmName}
              onChange={(e) => setConfirmName(e.target.value)}
              placeholder={projectName}
              disabled={isPending}
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-[var(--radius-sm)] border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
            />
          </div>
        </div>
      </Dialog.Body>
      <Dialog.Footer>
        <div className="flex w-full justify-end gap-2">
          <Button variant="secondary" onClick={() => dialog.close()} disabled={isPending}>
            취소
          </Button>
          <Button
            variant="danger"
            onClick={() => deleteProject()}
            disabled={!isMatch || isPending}
            isLoading={isPending}
          >
            프로젝트 삭제
          </Button>
        </div>
      </Dialog.Footer>
    </>
  );
}
