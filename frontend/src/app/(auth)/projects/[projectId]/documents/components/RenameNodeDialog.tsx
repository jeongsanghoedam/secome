'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import {
  ALL_DOCUMENTS_QUERY_KEY,
  DOC_ERROR_MESSAGES,
  DOCUMENT_QUERY_KEY,
  DOCUMENT_TITLE_MAX_LENGTH,
  FOLDER_NAME_HINT,
  FOLDER_SEARCH_QUERY_KEY,
  TREE_QUERY_KEY,
  TreeNode,
  useFolderNameInput,
} from '@/hooks/useDocuments';
import { ApiError, api } from '@/lib/api';

/**
 * 탐색기 우클릭 '이름 변경'. 폴더는 생성과 같은 이름 규칙을 타고,
 * 문서 제목은 공백만 아니면 된다(300자 제한). 제목만 바꾸는 PATCH 라
 * 본문을 덮어쓸 위험이 없다 — 편집 화면의 저장(PUT)과는 다른 경로다.
 */
export function RenameNodeDialog({ projectId, node }: { projectId: string; node: TreeNode }) {
  const isFolder = node.type === 'FOLDER';
  const queryClient = useQueryClient();

  const folderField = useFolderNameInput(node.title);
  const [docTitle, setDocTitle] = useState(node.title);

  const { mutate: rename, isPending } = useMutation({
    mutationFn: (name: string) =>
      isFolder
        ? api.patch(`/api/folders/${node.id}`, { name })
        : api.patch(`/api/documents/${node.id}`, { title: name }),
    onSuccess: (_, name) => {
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      if (isFolder) {
        queryClient.invalidateQueries({ queryKey: FOLDER_SEARCH_QUERY_KEY(projectId) });
        // 폴더 이름은 하위 모든 문서 상세의 folderPath(브레드크럼)에 들어간다
        queryClient.invalidateQueries({ queryKey: ALL_DOCUMENTS_QUERY_KEY });
      } else {
        queryClient.invalidateQueries({ queryKey: DOCUMENT_QUERY_KEY(node.id) });
      }
      toast.success(`'${name}' 으로 이름을 바꿨습니다.`);
      dialog.close();
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '이름 변경에 실패했습니다.');
    },
  });

  const trimmed = isFolder ? folderField.trimmed : docTitle.trim();
  const message = isFolder ? (folderField.rejection ?? folderField.invalidReason) : null;
  const canSubmit =
    trimmed.length > 0 &&
    trimmed !== node.title &&
    (!isFolder || !folderField.invalidReason) &&
    !isPending;

  return (
    <Dialog>
      <Dialog.Header>이름 변경</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-2">
        <p className="text-text-secondary text-sm">
          &lsquo;{node.title}&rsquo; {isFolder ? '폴더' : '문서'}의 새 이름을 입력하세요.
        </p>
        <input
          autoFocus
          aria-label="새 이름"
          aria-invalid={isFolder && !!folderField.invalidReason}
          {...(isFolder
            ? folderField.inputProps
            : {
                value: docTitle,
                maxLength: DOCUMENT_TITLE_MAX_LENGTH,
                onChange: (e: React.ChangeEvent<HTMLInputElement>) => setDocTitle(e.target.value),
              })}
          onKeyDown={(e) => {
            // 조합 중의 Enter 는 한글 확정이다 — 그걸 제출로 받으면 글자를 마치자마자 바뀐다.
            if (e.nativeEvent.isComposing) return;
            if (e.key === 'Enter' && canSubmit) rename(trimmed);
          }}
          className="border-border text-text-primary bg-bg-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
        />
        {isFolder && (
          <p className={`text-xs ${message ? 'text-error' : 'text-text-muted'}`}>
            {message ?? FOLDER_NAME_HINT}
          </p>
        )}
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button disabled={!canSubmit} isLoading={isPending} onClick={() => rename(trimmed)}>
          변경
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
