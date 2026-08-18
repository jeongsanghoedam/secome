'use client';

import { Check, ChevronDown, LogIn, Pencil, Plus, Trash2 } from 'lucide-react';
import Link from 'next/link';
import { useParams, useRouter } from 'next/navigation';
import { useEffect, useState, useRef } from 'react';

import { dialog, Dialog, Tooltip } from '@/components/common';
import CreateProjectForm from '@/components/onboarding/CreateProjectForm';
import JoinProjectForm from '@/components/onboarding/JoinProjectForm';
import { useMember } from '@/hooks/useMember';
import { useProjectDetail } from '@/hooks/useProjectDetail';
import { useProjects } from '@/hooks/useProjects';

import { DeleteProjectDialog } from './DeleteProjectDialog';
import { EditProjectDialog } from './EditProjectDialog';
import { ProjectAvatar } from './ProjectAvatar';

export default function SidebarHeader() {
  const { projectId } = useParams<{ projectId: string }>();
  const router = useRouter();
  const { data: projects = [] } = useProjects();
  const { data: projectDetail } = useProjectDetail(projectId);
  const { data: plMember } = useMember(projectDetail?.createdBy);
  const [isOpen, setIsOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const currentProject = projects.find((p) => p.projectId === Number(projectId));

  return (
    // h-12 = 전역 헤더와 같은 높이 — 색차가 없는 흰 바디에서 상단 라인이 한 줄로 이어진다.
    <div className="border-border relative flex h-12 items-center border-b px-2" ref={dropdownRef}>
      <button
        onClick={() => setIsOpen(!isOpen)}
        className="hover:bg-bg-hover flex w-full items-center justify-between rounded-md px-2 py-1 transition-colors"
      >
        <div className="flex items-center gap-3">
          <ProjectAvatar
            imageUrl={currentProject?.imageUrl}
            name={currentProject?.projectName}
          />
          <span className="text-text-primary w-32 truncate text-left text-base font-bold">
            {currentProject ? currentProject.projectName : 'SeCoMe'}
          </span>
        </div>
        <ChevronDown
          size={16}
          className={`text-text-secondary shrink-0 transition-transform ${isOpen ? '' : '-rotate-180'}`}
        />
      </button>

      {isOpen && projects.length > 0 && (
        <div className="bg-bg-primary shadow-card border-border absolute top-14 right-2 left-2 z-50 rounded-md border py-1">
          {currentProject && (
            <div className="flex items-center justify-between gap-2 px-3 py-2">
              <div className="flex flex-col overflow-hidden">
                <span className="text-text-primary truncate text-sm font-semibold">
                  {projectDetail?.projectName || currentProject.projectName}
                </span>
                {projectDetail && (
                  <div className="text-text-muted mt-1 flex shrink-0 flex-wrap items-center gap-1 text-xs">
                    {plMember && (
                      <span className="truncate">
                        PL: {plMember.name || plMember.email || '이름 없음'}
                      </span>
                    )}
                    <span>
                      멤버 {projectDetail.memberCount}명 / 생성:{' '}
                      {new Date(projectDetail.createdAt).toLocaleDateString()}
                    </span>
                  </div>
                )}
              </div>
              <div className="flex shrink-0 items-center gap-1">
                <Tooltip content="프로젝트 정보 수정" position="top">
                  <button
                    onClick={() => {
                      setIsOpen(false);
                      dialog.open(
                        <EditProjectDialog
                          projectId={currentProject.projectId}
                          initialName={projectDetail?.projectName || currentProject.projectName}
                          initialDescription={projectDetail?.description || ''}
                          initialImageUrl={currentProject.imageUrl}
                        />,
                      );
                    }}
                    className="hover:bg-bg-hover text-text-secondary rounded-md p-1.5 transition-colors"
                  >
                    <Pencil size={16} />
                  </button>
                </Tooltip>

                <Tooltip content="현재 프로젝트 삭제" position="top">
                  <button
                    onClick={() => {
                      setIsOpen(false);
                      dialog.open(
                        <DeleteProjectDialog
                          projectId={currentProject.projectId}
                          projectName={currentProject.projectName}
                        />,
                      );
                    }}
                    className="text-error hover:bg-error/10 rounded-md p-1.5 transition-colors"
                  >
                    <Trash2 size={16} />
                  </button>
                </Tooltip>
              </div>
            </div>
          )}

          <div className="bg-border my-1 h-px" />

          {projects.map((p) => (
            <Link
              key={p.projectId}
              href={`/projects/${p.projectId}/dashboard`}
              onClick={() => setIsOpen(false)}
              className="text-text-primary hover:bg-bg-hover flex items-center justify-between gap-2 px-3 py-2 text-sm transition-colors"
            >
              <span className="flex min-w-0 items-center gap-2">
                <ProjectAvatar
                  imageUrl={p.imageUrl}
                  name={p.projectName}
                  size="h-5 w-5"
                  iconSize={12}
                />
                <span className="truncate">{p.projectName}</span>
              </span>
              {p.projectId === Number(projectId) && (
                <Check size={14} className="text-text-primary" />
              )}
            </Link>
          ))}

          <div className="bg-border my-1 h-px" />

          <button
            onClick={() => {
              setIsOpen(false);
              dialog.open(
                <Dialog.Body>
                  <CreateProjectForm
                    onBack={() => dialog.close()}
                    onSuccess={(newProjectId) => {
                      dialog.close();
                      if (newProjectId) {
                        router.push(`/projects/${newProjectId}/dashboard?setup=1`);
                      }
                    }}
                  />
                </Dialog.Body>,
              );
            }}
            className="text-text-primary hover:bg-bg-hover flex w-full items-center gap-2 px-3 py-2 text-sm transition-colors"
          >
            <Plus size={16} className="text-text-secondary" />
            <span>새 프로젝트 생성</span>
          </button>

          <button
            onClick={() => {
              setIsOpen(false);
              dialog.open(
                <Dialog.Body>
                  <JoinProjectForm
                    onBack={() => dialog.close()}
                    onSuccess={(joinedProjectId) => {
                      dialog.close();
                      router.push(`/projects/${joinedProjectId}/dashboard`);
                    }}
                  />
                </Dialog.Body>,
              );
            }}
            className="text-text-primary hover:bg-bg-hover flex w-full items-center gap-2 px-3 py-2 text-sm transition-colors"
          >
            <LogIn size={16} className="text-text-secondary" />
            <span>프로젝트 참가</span>
          </button>
        </div>
      )}
    </div>
  );
}
