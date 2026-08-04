'use client';

import { FolderInput, Pencil, Trash2 } from 'lucide-react';
import { useEffect, useRef } from 'react';

const MENU_WIDTH = 160;
/** 항목 3개 기준 대략적 높이. 화면 아래로 삐져나가지 않게 잡는 용도라 정확할 필요 없다 */
const MENU_HEIGHT = 120;

/**
 * 탐색기 타일 우클릭 메뉴. 공용 컨텍스트 메뉴 프리미티브가 없어
 * SidebarHeader 드롭다운 패턴(바깥 mousedown 으로 닫기)을 따른다.
 */
export function NodeContextMenu({
  position,
  onClose,
  onRename,
  onMove,
  onDelete,
}: {
  position: { x: number; y: number };
  onClose: () => void;
  onRename: () => void;
  onMove: () => void;
  onDelete: () => void;
}) {
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const onMouseDown = (e: MouseEvent) => {
      if (!ref.current?.contains(e.target as Node)) onClose();
    };
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    document.addEventListener('mousedown', onMouseDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onMouseDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [onClose]);

  const itemClass =
    'hover:bg-bg-hover flex w-full items-center gap-2 px-3 py-1.5 text-sm transition-colors';

  return (
    <div
      ref={ref}
      style={{
        left: Math.min(position.x, window.innerWidth - MENU_WIDTH - 8),
        top: Math.min(position.y, window.innerHeight - MENU_HEIGHT - 8),
      }}
      className="bg-bg-primary border-border fixed z-50 w-40 rounded-md border py-1 shadow-(--shadow-dropdown)"
    >
      <button type="button" className={`${itemClass} text-text-primary`} onClick={onRename}>
        <Pencil size={14} /> 이름 변경
      </button>
      <button type="button" className={`${itemClass} text-text-primary`} onClick={onMove}>
        <FolderInput size={14} /> 이동
      </button>
      <button type="button" className={`${itemClass} text-error`} onClick={onDelete}>
        <Trash2 size={14} /> 삭제
      </button>
    </div>
  );
}
