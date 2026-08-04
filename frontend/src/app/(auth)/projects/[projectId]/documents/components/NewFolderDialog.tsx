'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';

import { Button, Dialog, dialog, toast } from '@/components/common';
import {
  DOC_ERROR_MESSAGES,
  FOLDER_NAME_HINT,
  FOLDER_SEARCH_QUERY_KEY,
  TREE_QUERY_KEY,
  useFolderNameInput,
} from '@/hooks/useDocuments';
import { api, ApiError } from '@/lib/api';

/** 지금 보고 있는 폴더 아래에 새 폴더를 만든다. parentId 가 null 이면 최상위다. */
export function NewFolderDialog({
  projectId,
  parentId,
  pathLabel,
}: {
  projectId: string;
  parentId: string | null;
  pathLabel: string;
}) {
  const queryClient = useQueryClient();
  const field = useFolderNameInput();

  const { mutate: create, isPending } = useMutation({
    mutationFn: (name: string) =>
      api.post<{ id: string }>(`/api/projects/${projectId}/folders`, {
        name,
        parentId: parentId ?? undefined,
      }),
    onSuccess: (_, name) => {
      // 폴더가 늘면 트리와 폴더 검색 결과가 함께 낡는다.
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      queryClient.invalidateQueries({ queryKey: FOLDER_SEARCH_QUERY_KEY(projectId) });
      toast.success(`'${name}' 폴더를 만들었습니다.`);
      dialog.close();
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '폴더 생성에 실패했습니다.');
    },
  });

  const message = field.rejection ?? field.invalidReason;
  const canSubmit = field.trimmed.length > 0 && !field.invalidReason && !isPending;

  return (
    <Dialog>
      <Dialog.Header>새 폴더</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-2">
        <p className="text-text-secondary text-sm">{pathLabel} 아래에 만듭니다.</p>
        <input
          autoFocus
          aria-label="폴더 이름"
          aria-invalid={!!field.invalidReason}
          placeholder="폴더 이름"
          {...field.inputProps}
          onKeyDown={(e) => {
            // 조합 중의 Enter 는 한글 확정이다 — 그걸 제출로 받으면 글자를 마치자마자 만들어진다.
            if (e.nativeEvent.isComposing) return;
            if (e.key === 'Enter' && canSubmit) create(field.trimmed);
          }}
          className="border-border text-text-primary bg-bg-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
        />
        <p className={`text-xs ${message ? 'text-error' : 'text-text-muted'}`}>
          {message ?? FOLDER_NAME_HINT}
        </p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button disabled={!canSubmit} isLoading={isPending} onClick={() => create(field.trimmed)}>
          만들기
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
