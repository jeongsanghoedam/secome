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
export function ReferenceDocumentsPanel({
  meetingId,
  readOnly = false,
}: {
  meetingId: string;
  /** 초대받지 않은 팀원 등 문서를 붙이고 뗄 수 없는 상태. 목록만 보여준다 */
  readOnly?: boolean;
}) {
  const { projectId } = useParams<{ projectId: string }>();

  const { data: tree, isLoading: treeLoading } = useProjectTree(projectId);
  const { data: attached, isLoading: attachedLoading, saveDocuments, isSaving } =
    useMeetingDocuments(meetingId);

  const documents = useMemo(() => flattenDocuments(tree ?? []), [tree]);

  const [selected, setSelected] = useState<Set<string>>(new Set());
  // 손댄 뒤에는 refetch(예: 다른 사람이 저장)가 선택을 덮어쓰지 않게 한다.
  // 저장이 성공하면 다시 서버 데이터에 동기화된다 — SessionPlanPanel 의 isEditing 과 같은 이유.
  const [dirty, setDirty] = useState(false);

  // 읽기 전용이면 프로젝트 문서 전체를 체크 안 된 채로 늘어놓지 않는다 — 고를 수 없는
  // 목록에서 알고 싶은 것은 "이 회의에 붙어 있는 문서"뿐이다.
  // 기준은 selected 가 아니라 서버가 준 attached 다 — selected 는 아래 effect 가 채우므로
  // 첫 렌더에 비어 있고, 그 한 프레임 동안 "붙은 문서 없음"이 스쳐 보인다.
  const attachedIds = useMemo(
    () => new Set((attached ?? []).map((doc) => doc.documentId)),
    [attached],
  );
  const visibleDocuments = readOnly ? documents.filter((doc) => attachedIds.has(doc.id)) : documents;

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
              {readOnly ? `참고 문서 ${attachedIds.size}개` : `${selected.size}개 선택`}
            </span>
            {/* 변경 사항이 있을 때만 노출 — 세션 설계 탭의 저장하기와 같은 규칙.
                이전엔 dirty 와 무관하게 항상 렌더링(비활성화만)돼 있어, 포털 콘텐츠 높이가
                탭마다 달라 헤더 정렬이 어긋나는 원인이기도 했다. */}
            {!readOnly && dirty && (
              <Button size="sm" onClick={handleSave} isLoading={isSaving}>
                저장하기
              </Button>
            )}
          </div>,
          portalTarget,
        )}

      {visibleDocuments.length === 0 ? (
        <div className="py-8 text-center">
          <p className="text-text-muted text-sm">
            {readOnly ? '이 회의에 붙은 참고 문서가 없습니다.' : '프로젝트에 문서가 없습니다.'}
          </p>
        </div>
      ) : (
        // 세션 설계 탭과 같은 플랫 행 — 카드형 hover(rounded-md + bg-bg-hover) 대신
        // border-b 하나로 다음 행과 나뉜다. 두 탭을 오갈 때 행 스타일이 갑자기
        // 바뀌어 보이던(카드 ↔ 플랫) 어긋남을 없앤다.
        <ul className="flex flex-col">
          {visibleDocuments.map((doc) => (
            <li key={doc.id}>
              <label
                className={`border-border flex items-center gap-3 border-b px-2 py-3 transition-colors ${
                  readOnly ? '' : 'hover:bg-msg-hover cursor-pointer'
                }`}
              >
                <input
                  type="checkbox"
                  checked={selected.has(doc.id)}
                  onChange={() => toggle(doc.id)}
                  disabled={readOnly}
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
