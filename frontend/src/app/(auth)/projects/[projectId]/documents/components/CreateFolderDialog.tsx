'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';

import { Button, Dialog, dialog, toast } from '@/components/common';
import { DOC_ERROR_MESSAGES, FOLDER_SEARCH_QUERY_KEY, TREE_QUERY_KEY } from '@/hooks/useDocuments';
import { api, ApiError } from '@/lib/api';

interface FolderCreateResponse {
  id: string;
  projectId: number;
  parentId: string | null;
  name: string;
  createdAt: string;
}

export function CreateFolderDialog({
  projectId,
  parentId,
  name,
  pathLabel,
  onCreated,
}: {
  projectId: string;
  parentId: string | null;
  name: string;
  pathLabel: string;
  onCreated: (folder: { id: string; name: string }) => void;
}) {
  const queryClient = useQueryClient();

  const { mutate: createFolder, isPending: loading } = useMutation({
    mutationFn: () =>
      api.post<FolderCreateResponse>(`/api/projects/${projectId}/folders`, {
        name,
        parentId: parentId ?? undefined,
      }),
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      queryClient.invalidateQueries({ queryKey: FOLDER_SEARCH_QUERY_KEY(projectId) });
      toast.success(`'${name}' 폴더를 만들었습니다.`);
      onCreated({ id: created.id, name: created.name });
      dialog.close();
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '폴더 생성에 실패했습니다.');
    },
  });

  return (
    <Dialog>
      <Dialog.Header>새 폴더 만들기</Dialog.Header>
      <Dialog.Body>
        <p className="text-text-secondary text-sm">
          <span className="text-text-primary font-medium">{pathLabel}</span> 아래에{' '}
          <span className="text-text-primary font-medium">&lsquo;{name}&rsquo;</span> 폴더를
          만들까요?
        </p>
        <p className="text-text-muted mt-2 text-xs">생성된 폴더가 바로 저장 위치로 선택됩니다.</p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button isLoading={loading} onClick={() => createFolder()}>
          만들기
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
