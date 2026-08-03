'use client';

import { useState } from 'react';

import { Button, Dialog, dialog } from '@/components/common';
import { TreeNode, useMoveNode } from '@/hooks/useDocuments';

import { FolderPathPicker, FolderSegment } from './FolderPathPicker';

/**
 * 탐색기 우클릭 '이동'. 대상 폴더는 저장 위치와 같은 FolderPathPicker 로 고른다.
 * 폴더를 자기 하위로 옮기는 순환은 서버가 409 로 거르고 토스트로 안내된다.
 */
export function MoveNodeDialog({ projectId, node }: { projectId: string; node: TreeNode }) {
  const [folderPath, setFolderPath] = useState<FolderSegment[]>([]);
  const { mutate: move, isPending } = useMoveNode(projectId);

  const handleMove = () =>
    move(
      {
        node: { type: node.type, id: node.id, title: node.title },
        targetId: folderPath.at(-1)?.id ?? null,
      },
      { onSuccess: () => dialog.close() },
    );

  return (
    <Dialog>
      <Dialog.Header>이동</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-2">
        <p className="text-text-secondary text-sm">
          &lsquo;{node.title}&rsquo; {node.type === 'FOLDER' ? '폴더' : '문서'}를 옮길 위치를
          선택하세요.
        </p>
        <FolderPathPicker projectId={projectId} value={folderPath} onChange={setFolderPath} />
        <p className="text-text-muted text-xs">선택하지 않으면 최상위로 이동합니다.</p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button isLoading={isPending} onClick={handleMove}>
          이동
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
