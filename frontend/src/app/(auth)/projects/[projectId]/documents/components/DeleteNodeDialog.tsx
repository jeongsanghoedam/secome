'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';

import { Button, Dialog, dialog, toast } from '@/components/common';
import {
  DOC_ERROR_MESSAGES,
  DOCUMENT_QUERY_KEY,
  FOLDER_SEARCH_QUERY_KEY,
  TREE_QUERY_KEY,
  TreeNode,
} from '@/hooks/useDocuments';
import { ApiError, api } from '@/lib/api';

/** 자손 폴더 수와 자손 문서 id 목록. 경고 문구와 삭제 후 캐시 정리가 함께 쓴다 */
function collectDescendants(node: TreeNode): { folders: number; documentIds: string[] } {
  let folders = 0;
  const documentIds: string[] = [];
  const walk = (parent: TreeNode) => {
    for (const child of parent.children) {
      if (child.type === 'FOLDER') {
        folders += 1;
        walk(child);
      } else {
        documentIds.push(child.id);
      }
    }
  };
  walk(node);
  return { folders, documentIds };
}

/**
 * 탐색기 우클릭 '삭제'. 폴더는 하위 폴더·문서가 통째로 지워지므로 개수를 세어 경고한다.
 * 문서 상세 페이지의 DeleteDocumentDialog 와 달리 삭제 후에도 탐색기에 머문다 —
 * 보고 있던 폴더가 지워진 경우는 탐색기의 기존 복귀 effect 가 처리한다.
 */
export function DeleteNodeDialog({ projectId, node }: { projectId: string; node: TreeNode }) {
  const isFolder = node.type === 'FOLDER';
  const queryClient = useQueryClient();
  const descendants = isFolder ? collectDescendants(node) : null;

  const { mutate: remove, isPending } = useMutation({
    mutationFn: () =>
      isFolder ? api.delete(`/api/folders/${node.id}`) : api.delete(`/api/documents/${node.id}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      if (isFolder) {
        queryClient.invalidateQueries({ queryKey: FOLDER_SEARCH_QUERY_KEY(projectId) });
        // 함께 지워진 하위 문서들의 상세 캐시도 걷어낸다 — 남겨두면 뒤로가기로
        // 삭제된 문서에 들어갔을 때 캐시된 내용이 잠깐 보인다
        descendants?.documentIds.forEach((id) =>
          queryClient.removeQueries({ queryKey: DOCUMENT_QUERY_KEY(id) }),
        );
      } else {
        queryClient.removeQueries({ queryKey: DOCUMENT_QUERY_KEY(node.id) });
      }
      toast.success(isFolder ? '폴더를 삭제했습니다.' : '문서를 삭제했습니다.');
      dialog.close();
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '삭제에 실패했습니다.');
    },
  });

  return (
    <Dialog>
      <Dialog.Header>{isFolder ? '폴더 삭제' : '문서 삭제'}</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-2">
        <p className="text-text-primary text-sm">
          &lsquo;{node.title}&rsquo; {isFolder ? '폴더를' : '문서를'} 삭제하시겠습니까?
        </p>
        {descendants && (descendants.folders > 0 || descendants.documentIds.length > 0) && (
          <p className="text-error text-sm">
            하위 폴더 {descendants.folders}개와 문서 {descendants.documentIds.length}개도 함께
            삭제됩니다.
          </p>
        )}
        <p className="text-text-secondary text-xs">삭제한 항목은 복구할 수 없습니다.</p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button variant="danger" isLoading={isPending} onClick={() => remove()}>
          삭제
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
