'use client';

import { ChevronDown, Check, Plus, Trash2 } from 'lucide-react';
import Link from 'next/link';
import { useParams, useRouter } from 'next/navigation';
import { useEffect, useState, useRef } from 'react';

import { dialog, Dialog } from '@/components/common';
import CreateProjectForm from '@/components/onboarding/CreateProjectForm';
import { useProjects } from '@/hooks/useProjects';

import { DeleteProjectDialog } from './DeleteProjectDialog';

interface Project {
  projectId: number;
  projectName: string;
  role: string;
}

export default function SidebarHeader() {
  const { projectId } = useParams<{ projectId: string }>();
  const router = useRouter();
  const { data: projects = [] } = useProjects();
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
    <div className="border-border relative flex h-16 items-center border-b px-2" ref={dropdownRef}>
      <button
        onClick={() => setIsOpen(!isOpen)}
        className="hover:bg-bg-hover flex w-full items-center justify-between rounded-md px-2 py-1 transition-colors"
      >
        <div className="flex items-center gap-3">
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-md bg-[#F4E1A1]">
            <span className="text-xl leading-none">🦊</span>
          </div>
          <span className="text-text-primary w-32 truncate text-left text-[15px] font-bold">
            {currentProject ? currentProject.projectName : 'SeCoMe'}
          </span>
        </div>
        <ChevronDown
          size={16}
          className={`text-text-secondary shrink-0 transition-transform ${isOpen ? 'rotate-180' : ''}`}
        />
      </button>

      {isOpen && projects.length > 0 && (
        <div className="bg-bg-primary shadow-card border-border absolute top-14 right-2 left-2 z-50 rounded-md border py-1">
          {currentProject && (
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
              className="text-error hover:bg-error/10 flex w-full items-center gap-2 px-3 py-2 text-sm transition-colors"
            >
              <Trash2 size={16} className="text-error" />
              <span>현재 프로젝트 삭제</span>
            </button>
          )}

          <div className="bg-border my-1 h-px" />

          {projects.map((p) => (
            <Link
              key={p.projectId}
              href={`/projects/${p.projectId}/dashboard`}
              onClick={() => setIsOpen(false)}
              className="text-text-primary hover:bg-bg-hover flex items-center justify-between px-3 py-2 text-sm transition-colors"
            >
              <span className="truncate">{p.projectName}</span>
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
                        router.push(`/projects/${newProjectId}/dashboard`);
                      }
                    }}
                  />
                </Dialog.Body>,
              );
            }}
            className="text-text-primary hover:bg-bg-hover flex w-full items-center gap-2 px-3 py-2 text-sm transition-colors"
          >
            <Plus size={16} className="text-text-secondary" />
            <span>프로젝트 생성하기</span>
          </button>
        </div>
      )}
    </div>
  );
}
