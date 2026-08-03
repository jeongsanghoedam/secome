'use client';

import { FileText, Folder, FolderPlus, PenLine } from 'lucide-react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect } from 'react';

import { Button, dialog, Loader } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { findFolder, folderChain, useProjectTree } from '@/hooks/useDocuments';

import { NewFolderDialog } from './components/NewFolderDialog';
import { PathBreadcrumb } from './components/PathBreadcrumb';

function DocumentsExplorer() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const { data: tree = [], isLoading } = useProjectTree(projectId);

  // 지금 위치는 URL 하나가 정한다 — 뒤로가기·새로고침·링크 공유가 그대로 동작하고,
  // 트리가 갱신돼도 화면 상태와 어긋날 여지가 없다.
  const folderId = useSearchParams().get('folder');
  const basePath = `/projects/${projectId}/documents`;
  const hrefOf = (id?: string) => (id ? `${basePath}?folder=${id}` : basePath);

  const current = folderId ? findFolder(tree, folderId) : null;
  const crumbs = folderId ? (folderChain(tree, folderId) ?? []) : [];
  const items = current ? current.children : tree;

  // 보고 있던 폴더가 사라졌으면(내가 지웠거나 다른 사람이 지웠거나) 최상위로 되돌린다.
  useEffect(() => {
    if (!isLoading && folderId && !current) {
      router.replace(basePath);
    }
  }, [isLoading, folderId, current, router, basePath]);

  if (isLoading) {
    return (
      <div className="flex h-full items-center justify-center">
        <Loader className="h-6 w-6" />
      </div>
    );
  }

  const openNewFolder = () =>
    dialog.open(
      <NewFolderDialog
        projectId={projectId}
        parentId={folderId}
        pathLabel={['문서', ...crumbs.map((c) => c.name)].join(' / ')}
      />,
    );

  if (tree.length === 0) {
    return (
      <div className="flex h-full flex-col items-center justify-center gap-4 p-8 text-center">
        <FileText size={40} className="text-text-muted" />
        <p className="text-text-secondary text-sm">아직 문서가 없습니다. 첫 문서를 작성해보세요.</p>
        <div className="flex gap-2">
          <Button variant="secondary" onClick={openNewFolder} className="flex gap-2">
            <FolderPlus size={16} /> 새 폴더
          </Button>
          <Button onClick={() => router.push(`${basePath}/write`)} className="flex gap-2">
            <PenLine size={16} /> 문서 작성하기
          </Button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {/* 브레드크럼·액션은 전역 헤더 슬롯으로 올린다 — 페이지 자체 헤더 줄을 만들지 않는다 */}
      <GlobalHeaderPortal slot="left">
        <PathBreadcrumb
          root={{ href: hrefOf(), current: !folderId }}
          items={crumbs.map((crumb, i) => ({
            id: crumb.id,
            name: crumb.name,
            type: 'FOLDER' as const,
            href: hrefOf(crumb.id),
            current: i === crumbs.length - 1,
          }))}
        />
      </GlobalHeaderPortal>
      <GlobalHeaderPortal slot="actions">
        {/* 헤더 안 버튼은 알림 벨과 같은 배경 없는(ghost) 스타일로 통일한다 */}
        <Button size="sm" variant="ghost" className="flex gap-1.5" onClick={openNewFolder}>
          <FolderPlus size={14} /> 새 폴더
        </Button>
        <Button
          size="sm"
          variant="ghost"
          className="flex gap-1.5"
          onClick={() => router.push(`${basePath}/write`)}
        >
          <PenLine size={14} /> 새 문서
        </Button>
      </GlobalHeaderPortal>

      {/* 아이콘 그리드 */}
      {items.length === 0 ? (
        <div className="text-text-muted flex flex-1 items-center justify-center text-sm">
          폴더가 비어 있습니다.
        </div>
      ) : (
        <div className="grid grid-cols-[repeat(auto-fill,minmax(100px,1fr))] content-start gap-1 overflow-y-auto p-4">
          {items.map((node) => (
            <button
              key={node.id}
              type="button"
              onClick={() =>
                router.push(node.type === 'FOLDER' ? hrefOf(node.id) : `${basePath}/${node.id}`)
              }
              className="hover:bg-msg-hover flex flex-col items-center gap-1.5 rounded-md p-3"
              title={node.title}
            >
              {node.type === 'FOLDER' ? (
                <Folder size={40} strokeWidth={1.25} className="text-warning fill-warning/20" />
              ) : (
                <FileText size={40} strokeWidth={1.25} className="text-text-secondary" />
              )}
              <span className="text-text-primary line-clamp-2 w-full text-center text-xs break-all">
                {node.title}
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export default function DocumentsExplorerPage() {
  return (
    <Suspense
      fallback={
        <div className="flex h-full items-center justify-center">
          <Loader className="h-6 w-6" />
        </div>
      }
    >
      <DocumentsExplorer />
    </Suspense>
  );
}
