'use client';

import { Folder, FolderPlus } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';

import { dialog } from '@/components/common';
import { FolderSuggestion, useFolderSearch } from '@/hooks/useDocuments';

import { CreateFolderDialog } from './CreateFolderDialog';

export interface FolderSegment {
  id: string;
  name: string;
}

/**
 * 문서를 넣을 폴더를 한 단계씩 골라 경로를 만드는 콤보박스.
 * 검색 범위는 항상 마지막으로 고른 폴더의 하위 전체다. 일치하는 폴더가 없으면 즉시 생성을 제안한다.
 * 키보드 동작(↑↓ 순환, Enter 선택, Escape 드롭다운 닫기)은 AddMemberDialog 와 동일하다.
 */
export function FolderPathPicker({
  projectId,
  value,
  onChange,
}: {
  projectId: string;
  value: FolderSegment[];
  onChange: (segments: FolderSegment[]) => void;
}) {
  const [keyword, setKeyword] = useState('');
  const [open, setOpen] = useState(false);
  const [focusedIndex, setFocusedIndex] = useState(0);

  const parentId = value.at(-1)?.id ?? null;
  const { data } = useFolderSearch(projectId, keyword, parentId);
  // 백엔드 미구현/오류 시 빈 제안으로 조용히 동작한다 — 폴더 만들기 행은 계속 쓸 수 있다
  const suggestions = useMemo(() => data ?? [], [data]);

  const trimmed = keyword.trim();
  // 검색과 같은 기준(대소문자 무시)으로 이미 있는 폴더인지 판단한다
  const canCreate =
    trimmed.length > 0 &&
    !suggestions.some((f) => f.name.toLowerCase() === trimmed.toLowerCase());
  // 드롭다운 행 = 검색 결과 + (마지막 행) 폴더 만들기
  const rowCount = suggestions.length + (canCreate ? 1 : 0);

  useEffect(() => setFocusedIndex(0), [suggestions, canCreate]);

  const showDropdown = open && trimmed.length > 0 && rowCount > 0;

  const selectFolder = (folder: FolderSuggestion) => {
    // 하위 전체 검색이라 중간 단계를 건너뛴 폴더가 올 수 있다.
    // folderId 로 쓰는 건 마지막 id 뿐이라, 표시명만 전체 경로로 잇는다.
    onChange([...value, { id: folder.id, name: folder.path.join(' / ') }]);
    setKeyword('');
    setOpen(false);
  };

  const openCreateDialog = () => {
    const pathLabel = ['문서', ...value.map((s) => s.name)].join(' / ');
    dialog.open(
      <CreateFolderDialog
        projectId={projectId}
        parentId={parentId}
        name={trimmed}
        pathLabel={pathLabel}
        onCreated={(folder) => {
          onChange([...value, folder]);
          setKeyword('');
        }}
      />,
    );
    setOpen(false);
  };

  const selectRow = (index: number) => {
    if (index < suggestions.length) {
      selectFolder(suggestions[index]);
    } else if (canCreate) {
      openCreateDialog();
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Backspace' && keyword === '' && value.length > 0) {
      onChange(value.slice(0, -1));
      return;
    }
    if (e.key === 'Enter') {
      e.preventDefault();
      if (showDropdown) selectRow(focusedIndex);
      return;
    }
    if (!showDropdown) return;
    if (e.key === 'ArrowDown') {
      e.preventDefault();
      setFocusedIndex((i) => (i + 1) % rowCount);
    } else if (e.key === 'ArrowUp') {
      e.preventDefault();
      setFocusedIndex((i) => (i - 1 + rowCount) % rowCount);
    } else if (e.key === 'Escape') {
      e.preventDefault();
      e.stopPropagation();
      setOpen(false);
    }
  };

  return (
    <div className="relative">
      <div className="border-border bg-bg-primary flex flex-wrap items-center gap-1 rounded-md border px-2 py-1.5">
        <span className="text-text-muted text-xs">문서 /</span>
        {value.map((segment, i) => (
          <span key={segment.id} className="text-text-primary flex items-center gap-1 text-xs">
            {segment.name}
            {i < value.length - 1 && <span className="text-text-muted">/</span>}
          </span>
        ))}
        <input
          role="combobox"
          aria-expanded={showDropdown}
          aria-controls="folder-suggestions"
          autoComplete="off"
          placeholder={value.length === 0 ? '폴더 검색 (비우면 최상위)' : '하위 폴더 검색'}
          value={keyword}
          onChange={(e) => {
            setKeyword(e.target.value);
            setOpen(true);
          }}
          onFocus={() => setOpen(true)}
          onBlur={() => setOpen(false)}
          onKeyDown={handleKeyDown}
          className="text-text-primary placeholder:text-text-muted min-w-24 flex-1 bg-transparent text-sm focus:outline-none"
        />
      </div>

      {showDropdown && (
        <ul
          id="folder-suggestions"
          role="listbox"
          // input 의 blur 로 드롭다운이 사라지기 전에 클릭이 동작하도록 mousedown 을 막는다
          onMouseDown={(e) => e.preventDefault()}
          className="border-border bg-bg-primary shadow-card absolute inset-x-0 top-full z-10 mt-1 rounded-md border"
        >
          {suggestions.map((folder, i) => (
            <li
              key={folder.id}
              role="option"
              aria-selected={i === focusedIndex}
              onMouseEnter={() => setFocusedIndex(i)}
              onClick={() => selectFolder(folder)}
              className={`flex cursor-pointer items-center gap-2 px-3 py-2 text-sm ${
                i === focusedIndex ? 'bg-bg-hover' : ''
              }`}
            >
              <Folder size={14} className="text-text-secondary shrink-0" />
              <span className="text-text-primary truncate">{folder.path.join(' / ')}</span>
            </li>
          ))}
          {canCreate && (
            <li
              role="option"
              aria-selected={focusedIndex === suggestions.length}
              onMouseEnter={() => setFocusedIndex(suggestions.length)}
              onClick={openCreateDialog}
              className={`flex cursor-pointer items-center gap-2 px-3 py-2 text-sm ${
                focusedIndex === suggestions.length ? 'bg-bg-hover' : ''
              }`}
            >
              <FolderPlus size={14} className="text-text-secondary shrink-0" />
              <span className="text-text-primary">
                &lsquo;{trimmed}&rsquo; 폴더 만들기
              </span>
            </li>
          )}
        </ul>
      )}
    </div>
  );
}
