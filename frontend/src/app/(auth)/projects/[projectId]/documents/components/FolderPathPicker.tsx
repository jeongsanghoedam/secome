'use client';

import { Folder, FolderPlus, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';

import { dialog, Loader } from '@/components/common';
import { FolderSuggestion, useFolderNameInput, useFolderSearch } from '@/hooks/useDocuments';

import { CreateFolderDialog } from './CreateFolderDialog';

/** 드롭다운에 한 번에 보여 줄 최대 개수. */
const MAX_SUGGESTIONS = 20;

export interface FolderSegment {
  id: string;
  /**
   * 최상위부터 이 폴더까지의 이름 배열. 검색 결과의 `path` 를 그대로 보관한다.
   *
   * 이름만 들고 있으면 안 된다 — 검색은 하위 전체를 훑기 때문에 결과의 path 에 이미 고른
   * 조상이 포함돼 있고, 그걸 앞 세그먼트 뒤에 이어 붙이면 조상이 두 번 찍힌다(API / API / aaa).
   */
  path: string[];
}

/**
 * 폴더를 한 단계씩 골라 경로를 만드는 콤보박스. 문서 저장 위치와 폴더 이동 대상이 함께 쓴다.
 * 검색 범위는 항상 마지막으로 고른 폴더의 하위 전체다. 검색이 끝난 뒤에도 일치하는 폴더가 없으면
 * 그때 생성을 제안한다.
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
  const keyword = useFolderNameInput();
  const [open, setOpen] = useState(false);
  const [focusedIndex, setFocusedIndex] = useState(0);

  const parent = value.at(-1) ?? null;
  const parentId = parent?.id ?? null;
  // 마지막으로 고른 폴더의 path 가 곧 지금까지의 전체 경로다. 세그먼트를 이어 붙이지 않는다.
  const currentPath = parent?.path ?? [];
  const { data, isSearching } = useFolderSearch(projectId, keyword.name, parentId);
  // 백엔드 미구현/오류 시 빈 제안으로 조용히 동작한다 — 폴더 만들기 행은 계속 쓸 수 있다
  const matches = useMemo(() => data ?? [], [data]);
  // 서버는 개수를 제한하지 않는다. 드롭다운이 화면을 덮지 않게 여기서 자른다.
  const suggestions = useMemo(() => matches.slice(0, MAX_SUGGESTIONS), [matches]);
  const truncated = matches.length > MAX_SUGGESTIONS;

  const trimmed = keyword.trimmed;
  // 중복은 "형제"만 따진다. 검색은 하위 전체를 훑기 때문에 손자까지 세면
  // API/legacy/aaa 가 있다는 이유로 API/aaa 를 못 만들게 된다.
  // 잘라내기 전 결과로 판단한다 — 잘린 뒤를 보면 있는 폴더를 또 만들게 된다.
  const isDuplicate = matches.some(
    (f) =>
      f.path.length === currentPath.length + 1 && f.name.toLowerCase() === trimmed.toLowerCase(),
  );
  // 검색이 끝난 뒤에만 만들기를 제안한다. 결과를 기다리지 않으면 이미 있는 폴더에도
  // "만들기"가 먼저 떠서, 한 번 더 누르면 같은 이름이 두 개 생긴다.
  const canCreate = trimmed.length > 0 && !keyword.invalidReason && !isSearching && !isDuplicate;
  // 드롭다운 행 = 검색 결과 + (마지막 행) 폴더 만들기
  const rowCount = suggestions.length + (canCreate ? 1 : 0);

  useEffect(() => setFocusedIndex(0), [suggestions, canCreate]);

  /**
   * 경로 조각 → 그 조각까지 남길 선택 개수.
   * 하위 전체 검색이라 한 번의 선택이 여러 단계를 건너뛸 수 있고, 건너뛴 조각은 id 를 모른다.
   * 그래서 실제로 고른 지점만 되돌아갈 수 있다.
   */
  const jumpTargets = new Map(value.map((segment, i) => [segment.path.length - 1, i + 1]));

  // 결과가 없어도 검색 중이면 패널을 띄운다 — 빈 화면 대신 진행 중임을 보여 준다.
  const showDropdown = open && trimmed.length > 0 && (rowCount > 0 || isSearching);
  // 방금 지워낸 문자를 먼저 알린다 — 사용자가 기다리는 건 직전 입력에 대한 반응이다.
  const message = keyword.rejection ?? keyword.invalidReason;

  const selectFolder = (folder: FolderSuggestion) => {
    // 검색은 하위 전체를 훑으므로 중간 단계를 건너뛴 폴더가 올 수 있다.
    // path 는 최상위부터의 전체 경로라 그대로 담는다 — 앞 세그먼트와 이어 붙이지 않는다.
    onChange([...value, { id: folder.id, path: folder.path }]);
    keyword.reset();
    setOpen(false);
  };

  const openCreateDialog = () => {
    dialog.open(
      <CreateFolderDialog
        projectId={projectId}
        parentId={parentId}
        name={trimmed}
        pathLabel={['문서', ...currentPath].join(' / ')}
        onCreated={(folder) => {
          // 새 폴더는 지금 경로의 바로 아래에 생긴다.
          onChange([...value, { id: folder.id, path: [...currentPath, folder.name] }]);
          keyword.reset();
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
    // 한글 조합 중의 Enter 는 "글자 확정"이지 "선택"이 아니다. 조합 중 키는 IME 에게 맡긴다.
    if (e.nativeEvent.isComposing) return;

    if (e.key === 'Backspace' && keyword.name === '' && value.length > 0) {
      onChange(value.slice(0, -1));
      return;
    }
    if (e.key === 'Enter') {
      e.preventDefault();
      if (showDropdown) selectRow(focusedIndex);
      return;
    }
    // 검색 중 패널에는 고를 행이 없다. rowCount 0 으로 나누면 focusedIndex 가 NaN 이 된다.
    if (!showDropdown || rowCount === 0) return;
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
        <button
          type="button"
          onClick={() => onChange([])}
          className="text-text-muted hover:text-text-primary text-xs"
        >
          문서 /
        </button>
        {/* 고른 폴더 뒤에는 구분자를 항상 붙인다 — 이어서 칠 자리가 하위 폴더임이 드러난다 */}
        {currentPath.map((name, i) => {
          const keep = jumpTargets.get(i);
          const isLast = i === currentPath.length - 1;

          return (
            // 형제·조상에 같은 이름이 있을 수 있어 위치를 키로 쓴다.
            <span key={`${i}-${name}`} className="flex items-center gap-1 text-xs">
              {keep && !isLast ? (
                <button
                  type="button"
                  onClick={() => onChange(value.slice(0, keep))}
                  className="text-text-secondary hover:text-text-primary"
                >
                  {name}
                </button>
              ) : (
                <span className="text-text-primary">{name}</span>
              )}
              <span className="text-text-muted">/</span>
            </span>
          );
        })}
        <input
          role="combobox"
          aria-expanded={showDropdown}
          aria-controls="folder-suggestions"
          aria-invalid={!!keyword.invalidReason}
          aria-describedby={message ? 'folder-path-message' : undefined}
          autoComplete="off"
          placeholder={value.length === 0 ? '폴더 검색 (비우면 최상위)' : '하위 폴더 검색'}
          {...keyword.inputProps}
          onFocus={() => setOpen(true)}
          onBlur={() => setOpen(false)}
          onKeyDown={handleKeyDown}
          className="text-text-primary placeholder:text-text-muted min-w-24 flex-1 bg-transparent text-sm focus:outline-none"
        />
        {value.length > 0 && (
          <button
            type="button"
            onClick={() => onChange([])}
            aria-label="저장 위치 초기화"
            className="text-text-muted hover:text-text-primary shrink-0"
          >
            <X size={14} />
          </button>
        )}
      </div>

      {message && (
        <p id="folder-path-message" role="alert" className="text-error mt-1 text-xs">
          {message}
        </p>
      )}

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
              <span className="text-text-primary">&lsquo;{trimmed}&rsquo; 폴더 만들기</span>
            </li>
          )}
          {isSearching && (
            // 고를 수 없는 안내 행이라 option 이 아니다 — 키보드 인덱스에도 들어가지 않는다.
            <li className="text-text-muted flex items-center gap-2 px-3 py-2 text-sm">
              <Loader className="h-3.5 w-3.5" />
              폴더를 찾는 중...
            </li>
          )}
          {truncated && (
            <li className="text-text-muted border-border border-t px-3 py-2 text-xs">
              {matches.length}개 중 {MAX_SUGGESTIONS}개만 표시했습니다. 이름을 더 입력해 좁혀
              보세요.
            </li>
          )}
        </ul>
      )}
    </div>
  );
}
