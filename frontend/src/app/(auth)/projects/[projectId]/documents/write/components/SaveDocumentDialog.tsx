'use client';

import { useState } from 'react';

import { Button, Dialog } from '@/components/common';
import { DOCUMENT_CATEGORY_LABELS, DocumentCategory } from '@/hooks/useDocuments';

import { FolderPathPicker, FolderSegment } from './FolderPathPicker';

/**
 * 작성 완료 시 카테고리·저장 위치를 정하는 오버레이.
 * 전역 dialog 스토어는 단일 슬롯이라(폴더 생성 확인 다이얼로그가 열리면 내용이 교체됨)
 * 이 오버레이는 페이지 로컬로 렌더한다 — 전역 다이얼로그는 네이티브 top-layer 라 이 위에 뜬다.
 */
export function SaveDocumentDialog({
  projectId,
  isEdit,
  initialCategory,
  saving,
  onSave,
  onClose,
}: {
  projectId: string;
  isEdit: boolean;
  initialCategory: DocumentCategory;
  saving: boolean;
  onSave: (category: DocumentCategory, folderId?: string) => void;
  onClose: () => void;
}) {
  const [category, setCategory] = useState<DocumentCategory>(initialCategory);
  const [folderPath, setFolderPath] = useState<FolderSegment[]>([]);

  return (
    <div
      className="fixed inset-0 z-(--z-modal) flex items-center justify-center bg-black/40"
      onClick={onClose}
    >
      <div
        className="bg-bg-primary w-full max-w-md rounded-(--radius-lg) shadow-(--shadow-modal)"
        onClick={(e) => e.stopPropagation()}
      >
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

            {!isEdit && (
              <div className="flex flex-col gap-1.5">
                <label className="text-text-primary text-sm font-medium">저장 위치</label>
                <FolderPathPicker
                  projectId={projectId}
                  value={folderPath}
                  onChange={setFolderPath}
                />
                <p className="text-text-muted text-xs">
                  폴더 이름을 검색해 한 단계씩 선택하세요. 없는 폴더는 바로 만들 수 있습니다.
                </p>
              </div>
            )}
          </Dialog.Body>
          <Dialog.Footer>
            <Button variant="outline" onClick={onClose}>
              취소
            </Button>
            <Button isLoading={saving} onClick={() => onSave(category, folderPath.at(-1)?.id)}>
              저장
            </Button>
          </Dialog.Footer>
        </Dialog>
      </div>
    </div>
  );
}
