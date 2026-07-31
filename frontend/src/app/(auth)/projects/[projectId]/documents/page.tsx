'use client';

import { FileText, Folder, PenLine } from 'lucide-react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect, useRef, useState } from 'react';

import { Button, Loader } from '@/components/common';
import { folderChain, TreeNode, useProjectTree } from '@/hooks/useDocuments';

import { PathBreadcrumb } from './components/PathBreadcrumb';

interface Crumb {
  id: string;
  name: string;
}

// 경로의 마지막 폴더가 담고 있는 노드들. 트리가 갱신돼 경로가 사라졌으면 null
function childrenAt(tree: TreeNode[], path: Crumb[]): TreeNode[] | null {
  let nodes = tree;
  for (const crumb of path) {
    const folder = nodes.find((node) => node.type === 'FOLDER' && node.id === crumb.id);
    if (!folder) return null;
    nodes = folder.children;
  }
  return nodes;
}

function DocumentsExplorer() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const { data: tree = [], isLoading } = useProjectTree(projectId);
  const [path, setPath] = useState<Crumb[]>([]);

  // ?folder= 로 진입하면 그 폴더를 연 상태로 시작한다 (문서 상세의 브레드크럼에서 사용).
  // ref 가드: 트리 refetch 로 effect 가 다시 돌아도 사용자가 이동한 경로를 덮지 않는다
  const folderParam = useSearchParams().get('folder');
  const appliedFolderParam = useRef<string | null>(null);
  useEffect(() => {
    if (!folderParam || folderParam === appliedFolderParam.current || tree.length === 0) return;
    const chain = folderChain(tree, folderParam);
    if (chain) setPath(chain);
    appliedFolderParam.current = folderParam;
  }, [folderParam, tree]);

  const resolved = childrenAt(tree, path);
  // 보고 있던 폴더가 삭제되면 루트로 되돌린다 (렌더 중 상태 조정 — 가드가 있어 한 번만 실행)
  if (!isLoading && !resolved && path.length > 0) {
    setPath([]);
  }
  const items = resolved ?? tree;

  if (isLoading) {
    return (
      <div className="flex h-full items-center justify-center">
        <Loader className="h-6 w-6" />
      </div>
    );
  }

  if (tree.length === 0) {
    return (
      <div className="flex h-full flex-col items-center justify-center gap-4 p-8 text-center">
        <FileText size={40} className="text-text-muted" />
        <p className="text-text-secondary text-sm">
          아직 문서가 없습니다. 첫 문서를 작성해보세요.
        </p>
        <Button
          onClick={() => router.push(`/projects/${projectId}/documents/write`)}
          className="flex gap-2"
        >
          <PenLine size={16} /> 문서 작성하기
        </Button>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {/* 탐색기 헤더: 브레드크럼 + 새 문서. 높이는 상세 페이지 헤더와 동일하게 고정 */}
      <div className="border-border flex h-14 shrink-0 items-center justify-between gap-4 border-b px-6">
        <PathBreadcrumb
          root={{ onClick: () => setPath([]), current: path.length === 0 }}
          items={path.map((crumb, i) => ({
            id: crumb.id,
            name: crumb.name,
            type: 'FOLDER',
            onClick: () => setPath(path.slice(0, i + 1)),
            current: i === path.length - 1,
          }))}
        />
        <Button
          size="sm"
          variant="secondary"
          className="flex shrink-0 gap-1.5"
          onClick={() => router.push(`/projects/${projectId}/documents/write`)}
        >
          <PenLine size={14} /> 새 문서
        </Button>
      </div>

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
                node.type === 'FOLDER'
                  ? setPath([...path, { id: node.id, name: node.title }])
                  : router.push(`/projects/${projectId}/documents/${node.id}`)
              }
              className="hover:bg-bg-hover flex flex-col items-center gap-1.5 rounded-md p-3"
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
