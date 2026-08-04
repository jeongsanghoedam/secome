'use client';

import { FileText } from 'lucide-react';
import { useParams } from 'next/navigation';
import { useEffect, useMemo, useState } from 'react';
import { createPortal } from 'react-dom';

import { Button, Loader, toast } from '@/components/common';
import { TreeNode, useProjectTree } from '@/hooks/useDocuments';
import { useMeetingDocuments } from '@/hooks/useMeetingDocuments';
import { ApiError } from '@/lib/api';

interface FlatDocument {
  id: string;
  title: string;
  /** 최상위부터의 폴더 경로. 루트 문서면 빈 문자열 */
  path: string;
}

function flattenDocuments(nodes: TreeNode[], trail: string[] = []): FlatDocument[] {
  return nodes.flatMap((node) =>
    node.type === 'DOCUMENT'
      ? [{ id: node.id, title: node.title, path: trail.join(' / ') }]
      : flattenDocuments(node.children, [...trail, node.title]),
  );
}

/**
 * 회의 참고 문서 선택. 프로젝트의 전체 문서 중 이 회의에 붙일 것을 고르고,
 * 저장 시 PUT 으로 전체 목록을 교체한다 (부분 수정 아님).
 */
export function ReferenceDocumentsPanel({ meetingId }: { meetingId: string }) {
  const { projectId } = useParams<{ projectId: string }>();

  const { data: tree, isLoading: treeLoading } = useProjectTree(projectId);
  const { data: attached, isLoading: attachedLoading, saveDocuments, isSaving } =
    useMeetingDocuments(meetingId);

  const documents = useMemo(() => flattenDocuments(tree ?? []), [tree]);

  const [selected, setSelected] = useState<Set<string>>(new Set());
  // 손댄 뒤에는 refetch(예: 다른 사람이 저장)가 선택을 덮어쓰지 않게 한다.
  // 저장이 성공하면 다시 서버 데이터에 동기화된다 — SessionPlanPanel 의 isEditing 과 같은 이유.
  const [dirty, setDirty] = useState(false);

  useEffect(() => {
    if (dirty || !attached) return;
    setSelected(new Set(attached.map((doc) => doc.documentId)));
  }, [attached, dirty]);

  const toggle = (id: string) => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
    setDirty(true);
  };

  const handleSave = () => {
    saveDocuments([...selected], {
      onSuccess: () => {
        toast.success('참고 문서가 저장되었습니다.');
        setDirty(false);
      },
      onError: (err) => {
        if (err instanceof ApiError && err.status === 403) {
          toast.error('회의 참가자만 참고 문서를 수정할 수 있습니다.');
        } else {
          toast.error('참고 문서 저장에 실패했습니다.');
        }
      },
    });
  };

  // 렌더 중에 찾으면 안 된다 — SessionPlanPanel 의 포털 주석 참고 (커밋 전이라 null 이 잡힌다)
  const [portalTarget, setPortalTarget] = useState<HTMLElement | null>(null);
  useEffect(() => {
    setPortalTarget(document.getElementById('session-action-portal'));
  }, []);

  if (treeLoading || attachedLoading) {
    return (
      <div className="flex flex-1 items-center justify-center">
        <Loader label="문서 목록을 불러오는 중" />
      </div>
    );
  }

  return (
    <div className="relative flex h-full flex-1 flex-col">
      {portalTarget &&
        createPortal(
          <div className="flex items-center gap-3">
            <span className="text-text-muted mt-1 text-xs font-normal">
              {selected.size}개 선택
            </span>
            <Button size="sm" onClick={handleSave} disabled={!dirty} isLoading={isSaving}>
              저장
            </Button>
          </div>,
          portalTarget,
        )}

      {documents.length === 0 ? (
        <div className="py-8 text-center">
          <p className="text-text-muted text-sm">프로젝트에 문서가 없습니다.</p>
        </div>
      ) : (
        <ul className="flex flex-col gap-1">
          {documents.map((doc) => (
            <li key={doc.id}>
              <label className="hover:bg-bg-hover flex cursor-pointer items-center gap-3 rounded-md px-3 py-2 transition-colors">
                <input
                  type="checkbox"
                  checked={selected.has(doc.id)}
                  onChange={() => toggle(doc.id)}
                  className="accent-btn-primary h-4 w-4 shrink-0"
                />
                <FileText size={14} className="text-text-secondary shrink-0" />
                <span className="text-text-primary min-w-0 truncate text-sm">{doc.title}</span>
                {doc.path && (
                  <span className="text-text-muted ml-auto shrink-0 text-xs">{doc.path}</span>
                )}
              </label>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
