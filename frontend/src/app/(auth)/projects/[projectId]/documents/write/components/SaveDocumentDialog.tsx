'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, Dialog, dialog, toast } from '@/components/common';
import {
  DOC_ERROR_MESSAGES,
  DOCUMENT_CATEGORY_LABELS,
  DOCUMENT_QUERY_KEY,
  DocumentCategory,
  DocumentDetail,
  FOLDER_NAME_HINT,
  TREE_QUERY_KEY,
} from '@/hooks/useDocuments';
import { api, ApiError } from '@/lib/api';

import { FolderPathPicker, FolderSegment } from '../../components/FolderPathPicker';

interface DocumentSaveResponse {
  id: string;
}

/**
 * 작성 완료 시 카테고리·저장 위치를 정하고 실제 저장까지 맡는다.
 * 저장 요청을 이 안에 두는 이유는 CreateFolderDialog 와 같다 — 전역 다이얼로그에 실린 내용은
 * 여는 쪽이 다시 그리지 않으므로, 진행 상태(isPending)를 밖에서 넘기면 버튼이 멈춘 채로 남는다.
 */
export function SaveDocumentDialog({
  projectId,
  initial,
  title,
  content,
  onSaved,
}: {
  projectId: string;
  /** 있으면 수정, 없으면 새 문서. */
  initial?: DocumentDetail;
  title: string;
  content: string;
  /** 저장이 끝났을 때. 작성 페이지가 이탈 경고를 푸는 데 쓴다. */
  onSaved?: () => void;
}) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const isEdit = !!initial;

  const [category, setCategory] = useState<DocumentCategory>(initial?.category ?? 'PLANNING');
  const [folderPath, setFolderPath] = useState<FolderSegment[]>([]);

  const { mutate: saveDocument, isPending: saving } = useMutation({
    mutationFn: () => {
      const body = { category, title, content };
      return isEdit
        ? api.put<DocumentSaveResponse>(`/api/projects/${projectId}/documents/${initial.id}`, body)
        : api.post<DocumentSaveResponse>(`/api/projects/${projectId}/documents`, {
            ...body,
            folderId: folderPath.at(-1)?.id,
          });
    },
    onSuccess: (saved) => {
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      if (isEdit) {
        queryClient.invalidateQueries({ queryKey: DOCUMENT_QUERY_KEY(initial.id) });
      }
      toast.success(isEdit ? '문서를 수정했습니다.' : '문서를 저장했습니다.');
      // 이동 전에 알린다 — 작성 페이지가 이탈 경고를 풀지 않으면 자기 저장 때문에 확인창이 뜬다.
      onSaved?.();
      dialog.close();
      router.replace(`/projects/${projectId}/documents/${isEdit ? initial.id : saved.id}`);
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '문서 저장에 실패했습니다.');
    },
  });

  return (
    <Dialog>
      <Dialog.Header>{isEdit ? '문서 수정' : '문서 저장'}</Dialog.Header>
      <Dialog.Body className="flex flex-col gap-4">
        <div className="flex flex-col gap-1.5">
          <label htmlFor="save-category" className="text-text-primary text-sm font-medium">
            카테고리
          </label>
          <select
            id="save-category"
            value={category}
            onChange={(e) => setCategory(e.target.value as DocumentCategory)}
            className="border-border text-text-primary bg-bg-primary rounded-md border px-3 py-2 text-sm focus:outline-none"
          >
            {Object.entries(DOCUMENT_CATEGORY_LABELS).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </div>

        {isEdit ? (
          // 수정 API 는 폴더를 받지 않는다(DocumentUpdateRequest). 못 바꾸는 걸 숨기지 말고 알린다.
          <p className="text-text-muted text-xs">저장 위치는 수정할 수 없습니다.</p>
        ) : (
          <div className="flex flex-col gap-1.5">
            <label className="text-text-primary text-sm font-medium">저장 위치</label>
            <FolderPathPicker projectId={projectId} value={folderPath} onChange={setFolderPath} />
            <p className="text-text-muted text-xs">
              폴더 이름을 검색해 한 단계씩 선택하세요. 없는 폴더는 바로 만들 수 있습니다.
              <br />
              {FOLDER_NAME_HINT}
            </p>
          </div>
        )}
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button isLoading={saving} onClick={() => saveDocument()}>
          저장
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
