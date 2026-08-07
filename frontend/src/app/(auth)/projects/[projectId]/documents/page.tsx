'use client';

import { FileText, Folder, FolderPlus, FolderUp, PenLine, Sparkles, Waypoints } from 'lucide-react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import { Suspense, useEffect, useMemo, useState } from 'react';

import { Button, dialog, Loader, Tooltip } from '@/components/common';
import { GlobalHeaderPortal } from '@/components/layout/GlobalHeaderPortal';
import { InitialDocsDialog } from '@/components/setup/InitialDocsDialog';
import {
  MoveNodeInput,
  TreeNode,
  findFolder,
  folderChain,
  useMoveNode,
  useProjectDocuments,
  useProjectTree,
  type DocumentCategory,
} from '@/hooks/useDocuments';
import { searchDocuments } from '@/lib/documentSearch';

import { DeleteNodeDialog } from './components/DeleteNodeDialog';
import { DocumentSearchBar } from './components/DocumentSearchBar';
import { DocumentSearchResults } from './components/DocumentSearchResults';
import { GraphDialog } from './components/GraphDialog';
import { MoveNodeDialog } from './components/MoveNodeDialog';
import { NewFolderDialog } from './components/NewFolderDialog';
import { NodeContextMenu } from './components/NodeContextMenu';
import { PathBreadcrumb } from './components/PathBreadcrumb';
import { RenameNodeDialog } from './components/RenameNodeDialog';

/** DnD 페이로드 식별자. 외부에서 끌어온 파일 등과 섞이지 않게 전용 MIME 을 쓴다 */
const NODE_MIME = 'application/x-secome-node';
/** 상위 폴더 drop 타일의 하이라이트 키. 폴더 id(UUID)와 겹치지 않는 값이면 된다 */
const PARENT_DROP_ID = '..';

/** 드롭된 DnD 페이로드. 우리 MIME 이 아니거나 깨졌으면 null */
function readPayload(e: React.DragEvent): MoveNodeInput['node'] | null {
  try {
    const payload = JSON.parse(e.dataTransfer.getData(NODE_MIME));
    return payload?.id ? payload : null;
  } catch {
    return null;
  }
}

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

  // 검색·필터는 URL 이 아니라 지역 상태다 — 폴더 위치(?folder=)와 달리 공유·복원할 값이 아니고,
  // 매 글자마다 라우터를 갈아 끼우면 히스토리가 더러워진다.
  const [keyword, setKeyword] = useState('');
  const [category, setCategory] = useState<DocumentCategory | null>(null);
  const isSearching = keyword.trim().length > 0 || category !== null;

  // 카테고리는 트리에 없고 목록에만 있다 — 경로는 트리에서, 카테고리·수정 시각은 목록에서 온다.
  // 대시보드·회의 패널이 쓰는 것과 같은 쿼리라 캐시를 공유한다.
  const { data: documents = [] } = useProjectDocuments(projectId);
  const searchResult = useMemo(
    () => searchDocuments({ tree, documents, keyword, category }),
    [tree, documents, keyword, category],
  );

  const [menu, setMenu] = useState<{ node: TreeNode; x: number; y: number } | null>(null);
  const [dragOverId, setDragOverId] = useState<string | null>(null);
  const { mutate: moveNode } = useMoveNode(projectId);

  // 보고 있던 폴더가 사라졌으면(내가 지웠거나 다른 사람이 지웠거나) 최상위로 되돌린다.
  useEffect(() => {
    if (!isLoading && folderId && !current) {
      router.replace(basePath);
    }
  }, [isLoading, folderId, current, router, basePath]);

  // 로딩·빈 상태에서도 헤더는 그린다 — 예전에는 아래 early return 들이 포털을 건너뛰어
  // 문서가 없는 프로젝트에서 헤더가 통째로 비어 있었다.
  const header = (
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
  );

  if (isLoading) {
    return (
      <>
        {header}
        <div className="flex h-full items-center justify-center">
          <Loader className="h-6 w-6" />
        </div>
      </>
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

  const openInitialDocs = () =>
    dialog.open(<InitialDocsDialog projectId={projectId} />, { className: 'max-w-xl' });

  const openGraph = () => dialog.open(<GraphDialog projectId={projectId} />, { fullscreen: true });

  if (tree.length === 0) {
    return (
      <>
        {header}
        <div className="flex h-full flex-col items-center justify-center gap-4 p-8 text-center">
          <FileText size={40} className="text-text-muted" />
          <p className="text-text-secondary text-sm">
            아직 문서가 없습니다. 첫 문서를 작성해보세요.
          </p>
          <div className="flex gap-2">
            <Button variant="secondary" onClick={openNewFolder} className="flex gap-2">
              <FolderPlus size={16} /> 새 폴더
            </Button>
            <Button onClick={() => router.push(`${basePath}/write`)} className="flex gap-2">
              <PenLine size={16} /> 문서 작성하기
            </Button>
            <Button variant="secondary" onClick={openInitialDocs} className="flex gap-2">
              <Sparkles size={16} /> AI 초기 문서 생성
            </Button>
          </div>
        </div>
      </>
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

      <DocumentSearchBar
        keyword={keyword}
        onKeywordChange={setKeyword}
        category={category}
        onCategoryChange={setCategory}
        categoryCounts={searchResult.categoryCounts}
      />

      {/* 검색·필터가 걸린 동안에는 트리를 접고 결과 목록으로 바꾼다 — 위치(폴더) 기준 탐색과
          이름 기준 탐색을 한 화면에 겹쳐 놓으면 지금 무엇을 보고 있는지 흐려진다 */}
      {isSearching ? (
        <DocumentSearchResults
          result={searchResult}
          keyword={keyword}
          basePath={basePath}
          hrefOfFolder={hrefOf}
        />
      ) : (
        <>
          {/* 아이콘 그리드 — 빈 폴더여도 '..' 타일은 첫 칸에 그대로 둔다 */}
          <div className="grid grid-cols-[repeat(auto-fill,minmax(100px,1fr))] content-start gap-1 overflow-y-auto p-4">
            {/* 폴더 안에서는 첫 칸에 '..' 타일을 상시로 둔다 — 클릭하면 위로 이동,
              드래그해 놓으면 부모로 꺼낸다. 드래그 때만 끼워 넣으면 아이템이 밀린다. */}
            {folderId && (
              <button
                type="button"
                title="상위 폴더"
                onClick={() => router.push(hrefOf(crumbs.at(-2)?.id))}
                onDragOver={(e) => {
                  if (!e.dataTransfer.types.includes(NODE_MIME)) return;
                  e.preventDefault();
                  e.dataTransfer.dropEffect = 'move';
                  setDragOverId(PARENT_DROP_ID);
                }}
                onDragLeave={() => setDragOverId((prev) => (prev === PARENT_DROP_ID ? null : prev))}
                onDrop={(e) => {
                  e.preventDefault();
                  setDragOverId(null);
                  const payload = readPayload(e);
                  if (!payload) return;
                  // 부모가 최상위면 null — 이동 API 의 '최상위로' 와 같은 표현이다
                  moveNode({ node: payload, targetId: crumbs.at(-2)?.id ?? null });
                }}
                className={`text-text-secondary flex flex-col items-center gap-1.5 rounded-md p-3 ${
                  dragOverId === PARENT_DROP_ID ? 'bg-bg-active' : 'hover:bg-msg-hover'
                }`}
              >
                <FolderUp size={40} strokeWidth={1.25} />
                <span className="line-clamp-2 w-full text-center text-xs">..</span>
              </button>
            )}
            {items.map((node) => (
              <button
                key={node.id}
                type="button"
                onClick={() =>
                  router.push(node.type === 'FOLDER' ? hrefOf(node.id) : `${basePath}/${node.id}`)
                }
                onContextMenu={(e) => {
                  e.preventDefault();
                  setMenu({ node, x: e.clientX, y: e.clientY });
                }}
                draggable
                onDragStart={(e) => {
                  e.dataTransfer.setData(
                    NODE_MIME,
                    JSON.stringify({ type: node.type, id: node.id, title: node.title }),
                  );
                  e.dataTransfer.effectAllowed = 'move';
                }}
                // 드롭 성공·취소 어느 쪽이든 마지막에 불린다 — 남은 하이라이트를 지운다
                onDragEnd={() => setDragOverId(null)}
                // 폴더만 drop 대상이다. dragover 중에는 보안상 getData 를 못 읽으므로 types 로 거른다.
                onDragOver={
                  node.type === 'FOLDER'
                    ? (e) => {
                        if (!e.dataTransfer.types.includes(NODE_MIME)) return;
                        e.preventDefault();
                        e.dataTransfer.dropEffect = 'move';
                        setDragOverId(node.id);
                      }
                    : undefined
                }
                onDragLeave={
                  node.type === 'FOLDER'
                    ? () => setDragOverId((prev) => (prev === node.id ? null : prev))
                    : undefined
                }
                onDrop={
                  node.type === 'FOLDER'
                    ? (e) => {
                        e.preventDefault();
                        setDragOverId(null);
                        const payload = readPayload(e);
                        // 자기 자신에게 드롭은 무시. 자기 하위로의 순환은 서버가 409 로 거른다.
                        if (!payload || payload.id === node.id) return;
                        moveNode({ node: payload, targetId: node.id });
                      }
                    : undefined
                }
                className={`flex flex-col items-center gap-1.5 rounded-md p-3 ${
                  dragOverId === node.id ? 'bg-bg-active' : 'hover:bg-msg-hover'
                }`}
                title={node.title}
              >
                {node.type === 'FOLDER' ? (
                  <Folder size={40} strokeWidth={1.25} className="text-warning fill-warning/20" />
                ) : (
                  <FileText size={40} strokeWidth={1.25} className="text-badge" />
                )}
                {/* 이름은 낱말 단위로 넘긴다. break-all 은 '회의 / 록' 처럼 글자 중간을
                    끊었다 — break-keep 은 띄어쓰기에서만 끊고(한글은 기본값이 음절 단위로
                    끊는다), 띄어쓰기가 없어 한 줄에 안 들어가는 이름만 break-words 가
                    비상용으로 쪼갠다. 그래도 넘치면 line-clamp-2 가 줄임표로 자른다. */}
                <span className="text-text-primary line-clamp-2 w-full text-center text-xs break-words break-keep">
                  {node.title}
                </span>
              </button>
            ))}
          </div>

          {items.length === 0 && (
            <div className="text-text-muted flex flex-1 items-center justify-center text-sm">
              폴더가 비어 있습니다.
            </div>
          )}
        </>
      )}

      {/* 우하단 플로팅 버튼(그래프·새 폴더·새 문서) — 스크롤은 그리드 안에서 일어나므로 페이지 기준
          absolute 로 제자리에 남고, 우측 패널이 열려도 콘텐츠 영역 안에 머문다 (fixed 였다면 패널에 깔린다) */}
      <div className="absolute right-6 bottom-6 z-30 flex gap-3">
        <Tooltip content="그래프" position="top">
          <button
            type="button"
            onClick={openGraph}
            aria-label="그래프"
            className="bg-bg-primary text-text-secondary border-border hover:bg-msg-hover hover:text-text-primary flex h-12 w-12 items-center justify-center rounded-full border transition-colors"
          >
            <Waypoints size={18} />
          </button>
        </Tooltip>
        <Tooltip content="새 폴더" position="top">
          <button
            type="button"
            onClick={openNewFolder}
            aria-label="새 폴더"
            className="bg-bg-primary text-text-secondary border-border hover:bg-msg-hover hover:text-text-primary flex h-12 w-12 items-center justify-center rounded-full border transition-colors"
          >
            <FolderPlus size={18} />
          </button>
        </Tooltip>
        <Tooltip content="새 문서" position="top">
          <button
            type="button"
            onClick={() => router.push(`${basePath}/write`)}
            aria-label="새 문서"
            className="bg-btn-primary text-btn-primary-text flex h-12 w-12 items-center justify-center rounded-full transition-opacity hover:opacity-90"
          >
            <PenLine size={18} />
          </button>
        </Tooltip>
      </div>

      {menu && (
        <NodeContextMenu
          position={{ x: menu.x, y: menu.y }}
          onClose={() => setMenu(null)}
          onRename={() => {
            setMenu(null);
            dialog.open(<RenameNodeDialog projectId={projectId} node={menu.node} />);
          }}
          onMove={() => {
            setMenu(null);
            dialog.open(<MoveNodeDialog projectId={projectId} node={menu.node} />);
          }}
          onDelete={() => {
            setMenu(null);
            dialog.open(<DeleteNodeDialog projectId={projectId} node={menu.node} />);
          }}
        />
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
