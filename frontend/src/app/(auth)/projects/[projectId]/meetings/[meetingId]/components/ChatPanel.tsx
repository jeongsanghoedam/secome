'use client';

import { X } from 'lucide-react';
import { Fragment, KeyboardEvent, useEffect, useRef, useState } from 'react';

import { ChatbotConversation } from '@/components/chatbot/ChatbotConversation';
import { MarkdownLinkInterceptContext, toast } from '@/components/common';
import { SendResult } from '@/hooks/useMeetingChat';
import { useMemberNames } from '@/hooks/useMemberNames';
import { MAX_BODY_LENGTH } from '@/lib/meetingChatProtocol';
import { pxToRem, remToPx } from '@/lib/utils';
import { MeetingChatEntry, useMeetingChatStore } from '@/store/useMeetingChatStore';
import { MIN_PANEL_REM, MAX_PANEL_REM, useMeetingPanelStore } from '@/store/useMeetingPanelStore';

import { EmojiBurst, EmojiSendButton, isEmojiOnly } from './EmojiSendButton';
import { DocumentsTab, MinutesTab, OpenItem, ReferenceDocsTab } from './PanelResourceTabs';

const timeFormat = new Intl.DateTimeFormat('ko-KR', { hour: '2-digit', minute: '2-digit' });

/** 같은 사람이 5분 안에 이어 보낸 메시지는 이름·시각을 다시 쓰지 않는다. */
const GROUP_WINDOW_MS = 5 * 60 * 1000;

// 라벨을 짧게 유지한다 — 패널 최소 너비(20rem)에서 다섯 탭과 닫기 버튼이 한 줄에 들어가야 한다.
// '참고'(이 회의에 붙인 문서)를 '문서'(프로젝트 전체) 앞에 둔다 — 좁은 것부터 넓은 것 순.
const TABS = [
  { key: 'CHAT', label: '메시지' },
  { key: 'BOT', label: '챗봇' },
  { key: 'REFS', label: '참고' },
  { key: 'DOCS', label: '문서' },
  { key: 'MINUTES', label: '회의록' },
] as const;

/** 대화(메시지·챗봇)와 자료(참고·문서·회의록) 사이 — 이 탭 앞에 구분선을 넣는다 */
const GROUP_BREAK_BEFORE = 'REFS';

type Tab = (typeof TABS)[number]['key'];

function showsAuthor(entry: MeetingChatEntry, previous: MeetingChatEntry | undefined): boolean {
  if (entry.kind !== 'chat') return false;
  if (!previous || previous.kind !== 'chat') return true;
  return previous.senderId !== entry.senderId || entry.sentAt - previous.sentAt > GROUP_WINDOW_MS;
}

export function ChatPanel({
  isOpen,
  projectId,
  meetingId,
  localIdentity,
  canChat,
  isSyncing,
  onSend,
  onClose,
}: {
  isOpen: boolean;
  projectId: string;
  /** 참고 문서 탭이 이 회의에 붙은 문서를 조회하는 데 쓴다 */
  meetingId: string;
  localIdentity: string | null;
  canChat: boolean;
  isSyncing: boolean;
  onSend: (body: string) => Promise<SendResult>;
  onClose: () => void;
}) {
  const entries = useMeetingChatStore((state) => state.entries);
  // 챗봇 대화는 나에게만 보인다 — 공개 메시지와 타임라인을 섞지 않고 탭으로 가른다.
  // 문서·회의록도 같은 패널의 탭이다 — 회의방을 떠나지 않고 참고할 수 있어야 한다.
  const [tab, setTab] = useState<Tab>('CHAT');
  // 대화 탭을 보고 있는지 스토어에 알린다 — 자료 탭에 있는 동안 온 메시지는 안 읽음으로 센다.
  // 별도 카운터를 만들지 않고 기존 unreadCount 판정을 넓혔다(토글 버튼 배지와 같은 값).
  const unreadCount = useMeetingChatStore((state) => state.unreadCount);
  const setChatTabActive = useMeetingChatStore((state) => state.setChatTabActive);
  useEffect(() => {
    setChatTabActive(tab === 'CHAT');
  }, [tab, isOpen, setChatTabActive]);
  // 한 번이라도 연 탭만 마운트한다 — 회의에 들어오기만 해도 문서·회의록을 조회하지 않게
  const [visited, setVisited] = useState<Set<Tab>>(() => new Set<Tab>(['CHAT', 'BOT']));
  const selectTab = (next: Tab) => {
    setTab(next);
    setVisited((prev) => (prev.has(next) ? prev : new Set(prev).add(next)));
  };

  // 리더에 열린 항목은 패널이 든다 — 챗봇 답변 속 문서·회의록 링크가 목록을 거치지 않고
  // 바로 리더를 열어야 해서, 탭 컴포넌트의 지역 상태로는 안 된다
  const [openDocument, setOpenDocument] = useState<OpenItem | null>(null);
  const [openMinutes, setOpenMinutes] = useState<OpenItem | null>(null);
  // 참고 탭은 자기 리더를 따로 든다 — 문서 탭과 열어 둔 항목을 공유하면 탭을 오갈 때
  // 보고 있던 문서가 서로 바뀐다
  const [openReference, setOpenReference] = useState<OpenItem | null>(null);

  // 이 프로젝트의 문서·회의록 링크만 패널 안 리더로 가로챈다. 그 외(다른 프로젝트,
  // 폴더 경로 등)는 false — 링크 기본 동작(새 탭)으로 넘긴다.
  const openInternal = (path: string): boolean => {
    const pathname = path.split(/[?#]/)[0];
    const documentMatch = pathname.match(
      new RegExp(`^/projects/${projectId}/documents/([0-9a-fA-F-]{36})$`),
    );
    if (documentMatch) {
      setOpenDocument({ id: documentMatch[1], title: '문서' });
      selectTab('DOCS');
      return true;
    }
    const minutesMatch = pathname.match(new RegExp(`^/projects/${projectId}/minutes/(\\d+)$`));
    if (minutesMatch) {
      setOpenMinutes({ id: minutesMatch[1], title: '회의록' });
      selectTab('MINUTES');
      return true;
    }
    return false;
  };
  const [draft, setDraft] = useState('');
  const listRef = useRef<HTMLDivElement>(null);
  // 위로 올려 과거 대화를 보는 중이면 새 메시지가 와도 끌어내리지 않는다
  const stickToBottomRef = useRef(true);

  // ── 패널 너비 리사이즈 (좌측 외곽선 핸들) ──────────────────────
  // 실측 px 로 다룬다(핸들이 clientX 로 움직인다). 확정된 너비는 rem 으로 기기에 남는다 —
  // 문서를 넓게 보려고 끌어 놓은 폭을 회의마다 다시 정하지 않게 한다.
  const widthRem = useMeetingPanelStore((state) => state.widthRem);
  const setWidthRem = useMeetingPanelStore((state) => state.setWidthRem);
  const [width, setWidth] = useState(() => remToPx(widthRem));
  const [isResizing, setIsResizing] = useState(false);
  const asideRef = useRef<HTMLElement>(null);
  const panelRef = useRef<HTMLDivElement>(null);
  const resizeRef = useRef<{
    startX: number;
    startWidth: number;
    lastX: number;
    nextWidth: number;
    raf: number;
  } | null>(null);

  const handleResizeStart = (e: React.PointerEvent<HTMLDivElement>) => {
    e.preventDefault();
    // 캡처해 두면 핸들 밖으로 나가도 move/up 이 계속 이 요소로 온다
    e.currentTarget.setPointerCapture(e.pointerId);
    resizeRef.current = {
      startX: e.clientX,
      startWidth: width,
      lastX: e.clientX,
      nextWidth: width,
      raf: 0,
    };
    setIsResizing(true);
  };

  const handleResizeMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const rs = resizeRef.current;
    if (!rs) return;
    rs.lastX = e.clientX;
    // pointermove 는 프레임보다 잦다 — rAF 로 묶어 프레임당 한 번만 반영한다
    if (rs.raf) return;
    rs.raf = requestAnimationFrame(() => {
      rs.raf = 0;
      // 패널이 오른쪽에 붙어 있으므로 왼쪽으로 끌수록 넓어진다
      rs.nextWidth = Math.min(
        remToPx(MAX_PANEL_REM),
        Math.max(remToPx(MIN_PANEL_REM), rs.startWidth + rs.startX - rs.lastX),
      );
      // 드래그 중에는 리렌더 없이 DOM 에 직접 쓴다 — 메시지 목록까지 프레임마다 다시 그리지 않는다
      if (asideRef.current) asideRef.current.style.width = `${rs.nextWidth}px`;
      if (panelRef.current) panelRef.current.style.width = `${rs.nextWidth}px`;
    });
  };

  const handleResizeEnd = () => {
    const rs = resizeRef.current;
    if (!rs) return;
    if (rs.raf) cancelAnimationFrame(rs.raf);
    resizeRef.current = null;
    // 드래그가 끝난 시점에 한 번만 상태로 확정하고 기기에 남긴다
    setWidth(rs.nextWidth);
    setWidthRem(pxToRem(rs.nextWidth));
    setIsResizing(false);
  };

  /** 두 번 클릭하면 기본 너비로 — 끌다가 어긋난 폭을 되돌리는 가장 빠른 길 */
  const handleResizeReset = () => {
    setWidth(remToPx(MIN_PANEL_REM));
    setWidthRem(MIN_PANEL_REM);
  };

  const displayName = useMemberNames(projectId);

  // 실제로 전송되는 길이는 trim 이후다 — 카운터도 같은 기준으로 세야 숫자가 맞는다.
  const bodyLength = draft.trim().length;
  const isTooLong = bodyLength > MAX_BODY_LENGTH;

  useEffect(() => {
    const list = listRef.current;
    if (list && stickToBottomRef.current) list.scrollTop = list.scrollHeight;
  }, [entries]);

  const handleScroll = () => {
    const list = listRef.current;
    if (!list) return;
    stickToBottomRef.current = list.scrollHeight - list.scrollTop - list.clientHeight < 40;
  };

  const submit = async () => {
    const body = draft.trim();
    if (!body) return;
    // 넘긴 채로 보내면 수신 측 스키마(body.max)가 조용히 버려 상대에게만 안 보인다.
    if (body.length > MAX_BODY_LENGTH) {
      toast.error(`메시지가 너무 깁니다 (${body.length} / ${MAX_BODY_LENGTH}자)`);
      return;
    }
    const result = await onSend(body);
    // throttled 는 사용자가 다시 누르면 되므로 입력을 지우지 않는다
    if (result === 'sent') setDraft('');
    if (result === 'failed') toast.error('메시지를 보내지 못했습니다.');
  };

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) {
      event.preventDefault();
      void submit();
    }
  };

  // 파티클을 붙일 이모지 항목들. 내가 보낸 것만이 아니라 상대가 보낸 것도 —
  // 스토어에 "새로" 들어온 단일 이모지 메시지를 감지해 터뜨린다.
  const [bursts, setBursts] = useState<{ entryId: string; emoji: string }[]>([]);
  // 이미 본 항목 id. 첫 렌더의 과거 로그와 백필(동기화)로 끼어든 옛 메시지는 터뜨리지 않는다.
  const burstSeenRef = useRef<Set<string> | null>(null);

  useEffect(() => {
    if (burstSeenRef.current === null) {
      burstSeenRef.current = new Set(entries.map((entry) => entry.id));
      return;
    }
    const seen = burstSeenRef.current;
    const fresh: { entryId: string; emoji: string }[] = [];
    for (const entry of entries) {
      if (seen.has(entry.id)) continue;
      seen.add(entry.id);
      // 동기화 중에 들어온 항목은 과거 대화의 백필이다 — 조용히 등록만 한다
      if (!isSyncing && entry.kind === 'chat' && isEmojiOnly(entry.body)) {
        fresh.push({ entryId: entry.id, emoji: entry.body });
      }
    }
    if (fresh.length > 0) setBursts((prev) => [...prev, ...fresh]);
  }, [entries, isSyncing]);

  const sendEmoji = async (emoji: string) => {
    // 파티클은 위 효과가 스토어에 추가된 내 메시지를 감지해 터뜨린다
    const result = await onSend(emoji);
    if (result === 'failed') toast.error('메시지를 보내지 못했습니다.');
  };

  return (
    // 사이드바처럼 메인 섹션을 밀어내며 열린다 — 오버레이가 아니라 flex 형제의 너비를 전환한다.
    // 닫힌 동안에도 마운트를 유지해 스크롤 위치를 보존하고, inert 로 포커스·클릭을 막는다.
    <aside
      ref={asideRef}
      inert={!isOpen}
      aria-hidden={!isOpen}
      style={{ width: isOpen ? width : 0 }}
      className={`shrink-0 overflow-hidden ${isResizing ? '' : 'transition-[width] duration-300'}`}
    >
      {/* 패널 안 마크다운(챗봇 답변·문서·회의록 본문)의 내부 문서/회의록 링크는
          페이지 이동 없이 이 패널의 리더로 열린다 */}
      <MarkdownLinkInterceptContext.Provider value={{ openInternal }}>
        {/* 회의 헤더(흰색·h-16)와 이어지는 한 장의 흰 표면 — 상단이 두 톤으로 갈라지지 않는다 */}
        <div
          ref={panelRef}
          style={{ width }}
          className="bg-bg-primary border-border relative flex h-full flex-col border-l"
        >
          {/* 좌측 외곽선 리사이즈 핸들. 그립을 늘 보여준다 — hover 색만으로는
              끌 수 있다는 걸 알 방법이 없어 아무도 쓰지 않는다 */}
          <div
            role="separator"
            aria-orientation="vertical"
            aria-label="패널 너비 조절"
            title="드래그로 너비 조절 · 두 번 클릭하면 기본 너비"
            onPointerDown={handleResizeStart}
            onPointerMove={handleResizeMove}
            onPointerUp={handleResizeEnd}
            onPointerCancel={handleResizeEnd}
            onDoubleClick={handleResizeReset}
            className="group hover:bg-bg-active absolute inset-y-0 left-0 z-10 flex w-1.5 cursor-col-resize touch-none items-center justify-center"
          >
            <span
              aria-hidden
              className="bg-border group-hover:bg-text-muted h-6 w-0.5 rounded-full transition-colors"
            />
          </div>
          {/* 탭바는 라벨 한 줄이면 충분하다 — 회의 헤더(h-16)에 맞춰 64px 을 쓰던 탓에
              라벨 위로 30px 이 비어 있었다. h-11 은 라벨을 세로 중앙에 두는 최소 높이이고
              (라벨 22px + pb 11px + 밑줄 2px), 줄어든 20px 은 그대로 대화·문서에 돌아간다.
              회의 헤더와 구분선이 어긋나지만, 패널은 별개의 표면이라 그대로 둔다. */}
          <div className="border-border flex h-11 shrink-0 items-center justify-between border-b px-4">
            {/* 엔트리 페이지 탭과 같은 밑줄 탭 — 밑줄이 헤더 하단 구분선에 맞닿는다.
              gap: 라벨끼리 붙어 읽기 힘들다는 피드백. 좌우 패딩을 늘리면 밑줄이 라벨보다
              한참 넓어져 어느 탭인지 흐려지므로 탭 사이를 띄운다(라벨 간격 13.2 → 17.6px).
              더 벌리면 최소 너비(20rem)에서 다섯 탭 + 닫기 버튼이 한 줄을 넘는다 */}
            <div className="flex h-full items-end gap-1">
              {TABS.map(({ key, label }) => (
                <Fragment key={key}>
                  {/* 대화 | 자료 — 성격이 다른 두 묶음을 1px 로 가른다. 라벨 다섯 개가
                      나열된 것보다 "왼쪽은 말, 오른쪽은 읽을 것"이 한눈에 읽힌다 */}
                  {key === GROUP_BREAK_BEFORE && (
                    <span aria-hidden className="bg-border h-4 w-px self-center" />
                  )}
                  <button
                    className={`relative border-b-2 px-1.5 pb-2.5 text-sm font-medium transition-colors ${
                      tab === key
                        ? 'border-text-primary text-text-primary'
                        : 'text-text-muted hover:text-text-secondary border-transparent'
                    }`}
                    onClick={() => selectTab(key)}
                  >
                    {label}
                    {/* 자료 탭을 보는 동안 온 메시지를 놓치지 않게. 개수가 아니라 점인 이유는
                        탭바에 남은 폭이 12px 뿐이라서다 — 숫자는 닫힌 상태의 토글 버튼이 보여준다.
                        absolute 라 폭을 먹지 않고 px-1.5 안쪽에 앉는다(옆 탭을 가리지 않는다) */}
                    {key === 'CHAT' && unreadCount > 0 && (
                      <>
                        <span
                          aria-hidden
                          className="bg-badge absolute top-1 right-0 h-1.5 w-1.5 rounded-full"
                        />
                        <span className="sr-only">읽지 않은 메시지 {unreadCount}개</span>
                      </>
                    )}
                  </button>
                </Fragment>
              ))}
            </div>
            <button
              onClick={onClose}
              title="패널 닫기"
              className="text-text-secondary hover:bg-bg-hover hover:text-text-primary flex h-7 w-7 shrink-0 items-center justify-center rounded-[var(--radius-sm)] transition-colors"
            >
              <X size={16} />
            </button>
          </div>

          {/* 두 탭 모두 마운트를 유지한다 — 전환해도 스크롤·초안·봇 대화가 남는다 */}
          <div className={tab === 'CHAT' ? 'flex min-h-0 flex-1 flex-col' : 'hidden'}>
            <div ref={listRef} onScroll={handleScroll} className="flex-1 overflow-y-auto py-2">
              {isSyncing && (
                <p className="text-text-muted px-4 py-1 text-center text-xs">
                  이전 대화를 불러오는 중...
                </p>
              )}

              {entries.length === 0 && !isSyncing && (
                <p className="text-text-muted px-4 py-6 text-center text-xs">
                  회의 중 주고받은 메시지가 여기에 표시됩니다.
                </p>
              )}

              {entries.map((entry, index) => {
                if (entry.kind === 'system') {
                  return (
                    <p key={entry.id} className="text-text-muted px-4 py-1 text-center text-xs">
                      {displayName(entry.actorId)}님이{' '}
                      {entry.action === 'join' ? '입장했습니다' : '퇴장했습니다'}
                    </p>
                  );
                }

                const withAuthor = showsAuthor(entry, entries[index - 1]);
                return (
                  <div
                    key={entry.id}
                    className={`hover:bg-msg-hover relative px-4 ${withAuthor ? 'pt-2' : ''}`}
                  >
                    {withAuthor && (
                      <div className="flex items-baseline gap-2">
                        <span className="text-text-primary text-sm font-semibold">
                          {displayName(entry.senderId)}
                          {entry.senderId === localIdentity && ' (나)'}
                        </span>
                        <span className="text-text-muted text-xs">
                          {timeFormat.format(entry.sentAt)}
                        </span>
                      </div>
                    )}
                    <p
                      className={`text-text-primary break-words whitespace-pre-wrap ${
                        isEmojiOnly(entry.body)
                          ? 'text-2xl leading-snug'
                          : 'text-sm leading-relaxed'
                      }`}
                    >
                      {entry.body}
                    </p>
                    {/* 방금 오간 이모지(보낸 것·받은 것 모두)에서 같은 이모지가 솟아오른다 */}
                    {bursts
                      .filter((b) => b.entryId === entry.id)
                      .map((b) => (
                        <EmojiBurst
                          key={b.entryId}
                          emoji={b.emoji}
                          onDone={() =>
                            setBursts((prev) => prev.filter((p) => p.entryId !== b.entryId))
                          }
                        />
                      ))}
                  </div>
                );
              })}
            </div>

            <div className="border-border shrink-0 border-t p-3">
              <div className="flex items-end gap-2">
                {/* 잘라내지 않는다 — 말없이 사라지면 보낸 줄 안다. 넘친 걸 보여주고 전송만 막는다.
                  fill 이 02 인 것은 패널이 흰 표면이라서다 — 흰 배경에 흰 입력은 경계가 사라진다 */}
                <textarea
                  value={draft}
                  onChange={(event) => setDraft(event.target.value)}
                  onKeyDown={handleKeyDown}
                  rows={2}
                  disabled={!canChat}
                  aria-invalid={isTooLong}
                  placeholder={canChat ? '메시지 입력' : '메시지를 보낼 수 없습니다'}
                  className={`bg-bg-tertiary text-text-primary placeholder:text-text-muted flex-1 resize-none rounded-[var(--radius-sm)] border px-2.5 py-2 text-sm focus:outline-none disabled:opacity-50 ${
                    isTooLong ? 'border-error' : 'border-border'
                  }`}
                />
                {/* 텍스트 전송은 Enter 가 맡는다 — 버튼 자리는 이모지 반응 전용 */}
                <EmojiSendButton onSend={sendEmoji} disabled={!canChat} />
              </div>
              {isTooLong && (
                <p className="text-error mt-2 text-right text-xs">
                  {bodyLength} / {MAX_BODY_LENGTH}자
                </p>
              )}
              {!canChat && (
                <p className="text-text-muted mt-2 text-xs">
                  이 회의 토큰에는 메시지 전송 권한이 없습니다.
                </p>
              )}
            </div>
          </div>

          {/* 챗봇 탭 — 나에게만 보이는 단발 질의응답. 프로젝트 어시스턴트와 같은 API 를 쓴다 */}
          <div className={tab === 'BOT' ? 'flex min-h-0 flex-1 flex-col' : 'hidden'}>
            <ChatbotConversation projectId={projectId} active={isOpen && tab === 'BOT'} />
          </div>

          {/* 문서·회의록 탭 — 열어 본 뒤에만 마운트한 채 남긴다. 회의 시작만으로 조회를 부르지
            않으면서, 한 번 본 뒤에는 목록 스크롤과 열어 둔 항목이 탭 전환에도 남는다. */}
          {visited.has('REFS') && (
            <div className={tab === 'REFS' ? 'flex min-h-0 flex-1 flex-col' : 'hidden'}>
              <ReferenceDocsTab
                projectId={projectId}
                meetingId={meetingId}
                open={openReference}
                onOpen={setOpenReference}
              />
            </div>
          )}
          {visited.has('DOCS') && (
            <div className={tab === 'DOCS' ? 'flex min-h-0 flex-1 flex-col' : 'hidden'}>
              <DocumentsTab projectId={projectId} open={openDocument} onOpen={setOpenDocument} />
            </div>
          )}
          {visited.has('MINUTES') && (
            <div className={tab === 'MINUTES' ? 'flex min-h-0 flex-1 flex-col' : 'hidden'}>
              <MinutesTab projectId={projectId} open={openMinutes} onOpen={setOpenMinutes} />
            </div>
          )}
        </div>
      </MarkdownLinkInterceptContext.Provider>
    </aside>
  );
}
