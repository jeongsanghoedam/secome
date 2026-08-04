'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Copy, RefreshCw } from 'lucide-react';

import { Button, Dialog, dialog, Loader, toast } from '@/components/common';
import { api, ApiError } from '@/lib/api';

interface InviteCodeResponse {
  /** 아직 발급된 적 없으면 null (404 가 아니다 — ProjectController 참고) */
  inviteCode: string | null;
}

const INVITE_CODE_QUERY_KEY = (projectId: string) => ['project', projectId, 'invite-code'];

/**
 * 초대 코드 확인·재발급. 조회는 멤버 누구나, 재발급은 리더만 —
 * 권한은 서버가 판단하고(PROJECT_001) 여기서는 결과만 알려 준다.
 */
export function InviteCodeDialog({ projectId }: { projectId: string }) {
  const queryClient = useQueryClient();

  const { data, isLoading } = useQuery({
    queryKey: INVITE_CODE_QUERY_KEY(projectId),
    queryFn: () => api.get<InviteCodeResponse>(`/api/projects/${projectId}/invite-code`),
  });
  const inviteCode = data?.inviteCode ?? null;

  const { mutate: issueCode, isPending: issuing } = useMutation({
    mutationFn: () => api.post<InviteCodeResponse>(`/api/projects/${projectId}/invite-code`),
    onSuccess: (issued) => {
      queryClient.setQueryData(INVITE_CODE_QUERY_KEY(projectId), issued);
      toast.success('새 초대 코드를 발급했습니다. 기존 코드는 더 이상 쓸 수 없습니다.');
    },
    onError: (error) => {
      const code = error instanceof ApiError ? error.code : '';
      toast.error(
        code === 'PROJECT_001'
          ? '초대 코드는 리더만 발급할 수 있습니다.'
          : '초대 코드 발급에 실패했습니다.',
      );
    },
  });

  const handleCopy = async () => {
    if (!inviteCode) return;
    try {
      await navigator.clipboard.writeText(inviteCode);
      toast.success('초대 코드를 복사했습니다.');
    } catch {
      toast.error('클립보드 복사에 실패했습니다.');
    }
  };

  return (
    <Dialog>
      <Dialog.Header>프로젝트 초대 코드</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-4">
        <p className="text-text-secondary text-sm">
          이 코드를 팀원에게 공유하면 온보딩 화면에서 프로젝트에 참가할 수 있습니다.
        </p>

        {isLoading ? (
          <div className="border-border bg-bg-secondary flex h-14 items-center justify-center rounded-md border">
            <Loader size={18} className="text-text-secondary" />
          </div>
        ) : (
          <div className="flex items-center gap-2">
            <div
              className={`border-border bg-bg-secondary flex h-14 flex-1 items-center justify-center rounded-md border font-mono text-2xl font-bold tracking-widest ${
                inviteCode
                  ? 'text-text-primary'
                  : 'text-text-muted text-sm font-normal tracking-normal'
              }`}
            >
              {inviteCode ?? '발급된 코드가 없습니다'}
            </div>
            <Button
              variant="secondary"
              className="h-14 w-14 shrink-0 px-0"
              onClick={handleCopy}
              disabled={!inviteCode}
              aria-label="초대 코드 복사"
              title="코드 복사"
            >
              <Copy size={20} />
            </Button>
          </div>
        )}

        <p className="text-text-muted text-xs">
          재발급하면 기존 코드는 즉시 무효화됩니다. 재발급은 리더만 할 수 있습니다.
        </p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          닫기
        </Button>
        <Button
          variant="secondary"
          className="flex items-center gap-2"
          onClick={() => issueCode()}
          isLoading={issuing}
        >
          <RefreshCw size={16} />
          {inviteCode ? '코드 재발급' : '초대 코드 발급'}
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
