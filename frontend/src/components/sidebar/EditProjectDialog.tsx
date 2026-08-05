'use client';

import { ImagePlus } from 'lucide-react';
import { useRef, useState } from 'react';

import { Button, dialog, Dialog, toast } from '@/components/common';
import {
  PROJECT_IMAGE_ACCEPT,
  PROJECT_IMAGE_MAX_BYTES,
  projectImageErrorMessage,
  useChangeProjectImage,
  useUpdateProject,
} from '@/hooks/useUpdateProject';
import { ApiError } from '@/lib/api';

import { ProjectAvatar } from './ProjectAvatar';

interface EditProjectDialogProps {
  projectId: number;
  initialName: string;
  initialDescription?: string;
  initialImageUrl?: string | null;
}

export function EditProjectDialog({
  projectId,
  initialName,
  initialDescription = '',
  initialImageUrl,
}: EditProjectDialogProps) {
  const [projectName, setProjectName] = useState(initialName);
  const [description, setDescription] = useState(initialDescription);

  const { mutate: updateProject, isPending } = useUpdateProject();
  const { mutate: changeImage, isPending: isUploading } = useChangeProjectImage();
  const fileInputRef = useRef<HTMLInputElement>(null);
  // 업로드 성공 즉시 새 이미지를 보여준다 — 목록 재조회를 기다리지 않는다
  const [imageUrl, setImageUrl] = useState<string | null | undefined>(initialImageUrl);

  const pickImage = (file: File | undefined) => {
    if (!file) return;
    // 서버도 막지만(PROJECT_010) 5MB 를 굳이 올려 보내고 기다릴 이유가 없다
    if (file.size > PROJECT_IMAGE_MAX_BYTES) {
      toast.error('이미지가 5MB 를 넘습니다.');
      return;
    }
    changeImage(
      { projectId, image: file },
      {
        onSuccess: (result) => {
          // 교체하면 URL 이 바뀐다 — 응답 값으로 갱신해야 예전(무효) URL 을 안 쓴다
          setImageUrl(result.imageUrl);
          toast.success('대표 이미지를 변경했습니다.');
        },
        // 형식 판별은 서버가 파일 바이트로 한다 — accept 로 걸러도 위조된 확장자는 여기서 걸린다
        onError: (error) => toast.error(projectImageErrorMessage(error)),
      },
    );
  };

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
            <span className="text-text-primary text-sm font-medium">대표 이미지</span>
            <div className="flex items-center gap-3">
              <ProjectAvatar
                imageUrl={imageUrl}
                name={projectName}
                size="h-14 w-14"
                iconSize={28}
              />
              <input
                ref={fileInputRef}
                type="file"
                accept={PROJECT_IMAGE_ACCEPT}
                className="hidden"
                onChange={(e) => {
                  pickImage(e.target.files?.[0]);
                  // 같은 파일을 다시 골라도 change 가 오도록 값을 비운다
                  e.target.value = '';
                }}
              />
              <Button
                variant="secondary"
                size="sm"
                className="flex gap-1.5"
                isLoading={isUploading}
                onClick={() => fileInputRef.current?.click()}
              >
                <ImagePlus size={14} /> {imageUrl ? '이미지 변경' : '이미지 등록'}
              </Button>
            </div>
            {/* 이미지는 고른 즉시 저장된다 — 아래 '수정하기'(이름·설명)와 별개다.
                권한도 다르다: 이미지는 멤버 누구나, 이름·설명은 리더만. */}
            <p className="text-text-muted text-xs">
              고르면 바로 저장돼요. png · jpeg · webp, 5MB 이하.
            </p>
          </div>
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
