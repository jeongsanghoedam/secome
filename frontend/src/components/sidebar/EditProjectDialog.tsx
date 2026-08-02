'use client';

import { useState } from 'react';

import { Button, dialog, Dialog, toast } from '@/components/common';
import { useUpdateProject } from '@/hooks/useUpdateProject';
import { ApiError } from '@/lib/api';

interface EditProjectDialogProps {
  projectId: number;
  initialName: string;
  initialDescription?: string;
}

export function EditProjectDialog({
  projectId,
  initialName,
  initialDescription = '',
}: EditProjectDialogProps) {
  const [projectName, setProjectName] = useState(initialName);
  const [description, setDescription] = useState(initialDescription);

  const { mutate: updateProject, isPending } = useUpdateProject();

  const handleUpdate = () => {
    if (!projectName.trim()) {
      toast.error('프로젝트 이름을 입력해주세요.');
      return;
    }

    updateProject(
      { projectId, projectName, description },
      {
        onSuccess: () => {
          toast.success('프로젝트 정보가 수정되었습니다.');
          dialog.close();
        },
        onError: (error) => {
          if (!(error instanceof ApiError)) {
            toast.error('프로젝트 수정에 실패했습니다.');
          } else if (error.code === 'PROJECT_001') {
            toast.error('요청자가 리더가 아닙니다. 리더만 수정할 수 있습니다.');
          } else {
            toast.error(error.message);
          }
        },
      },
    );
  };

  return (
    <>
      <Dialog.Header>프로젝트 정보 수정</Dialog.Header>
      <Dialog.Body>
        <div className="mt-2 flex flex-col gap-4">
          <div className="flex flex-col gap-2">
            <label className="text-text-primary text-sm font-medium">
              프로젝트 이름 <span className="text-error">*</span>
            </label>
            <input
              type="text"
              value={projectName}
              onChange={(e) => setProjectName(e.target.value)}
              placeholder="프로젝트 이름을 입력하세요"
              disabled={isPending}
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-[var(--radius-sm)] border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
            />
          </div>
          <div className="flex flex-col gap-2">
            <label className="text-text-primary text-sm font-medium">프로젝트 설명</label>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="프로젝트에 대한 설명을 입력하세요"
              disabled={isPending}
              rows={3}
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary resize-none rounded-[var(--radius-sm)] border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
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
            variant="primary"
            onClick={handleUpdate}
            disabled={!projectName.trim() || isPending}
            isLoading={isPending}
          >
            수정하기
          </Button>
        </div>
      </Dialog.Footer>
    </>
  );
}
