'use client';

import { LocalParticipant, RemoteParticipant, Track, TrackPublication } from 'livekit-client';
import { useCallback, useEffect, useRef, useState } from 'react';

import { remToPx } from '@/lib/utils';

import { ParticipantAvatar } from './ParticipantAvatar';
import { ParticipantCard } from './ParticipantCard';
import { VideoTrack } from './VideoTrack';

/**
 * 화면 공유 레이아웃 전환 폭. **뷰포트가 아니라 스테이지(메인 섹션) 실제 폭** 기준이다 —
 * 우측 패널을 넓히면 뷰포트는 그대로인데 스테이지만 좁아지므로, 미디어 쿼리로는
 * 이 상황을 잡을 수 없다(패널을 720px 까지 열면 공유 화면이 참가자 열에 짓눌렸다).
 *
 * <p>단위는 rem 이다 — 앱 배율을 올리면 타일·이름도 함께 커지므로 전환 지점도 같이
 * 올라가야 같은 밀도가 유지된다. px 로 박으면 배율만 오른 채 전환 폭은 그대로여서
 * 화면이 짓눌린다.
 */
const SIDE_COLUMN_MIN_REM = 80; /* 배율 100% 에서 1280px */
/** 이 아래로 좁아지면 참가자 영상을 접고 프로필만 남긴다 */
const VIDEO_STRIP_MIN_REM = 43.75; /* 700px */

/**
 * 스테이지의 실제 폭. ResizeObserver 는 관찰 직후 한 번 불려 첫 페인트 전에 값이 채워진다.
 *
 * <p><b>콜백 ref 로 붙인다.</b> 측정 대상 div 는 화면 공유가 시작될 때 비로소 생기는데,
 * {@code useEffect(fn, [])} 는 컴포넌트 마운트(= 회의 입장, 공유 전) 때 한 번만 돌아
 * 그 시점엔 노드가 없어 관찰이 붙지 못한다. 콜백 ref 는 노드가 붙고 떨어질 때마다 불린다.
 */
function useStageWidth() {
  // 측정 전에는 넓은 화면으로 가정한다 — 대부분의 경우가 그렇고, 좁을 때만 한 프레임 어긋난다
  const [width, setWidth] = useState(Number.POSITIVE_INFINITY);
  const observerRef = useRef<ResizeObserver | null>(null);

  const ref = useCallback((node: HTMLDivElement | null) => {
    observerRef.current?.disconnect();
    if (!node) return;
    const observer = new ResizeObserver(([entry]) => setWidth(entry.contentRect.width));
    observer.observe(node);
    observerRef.current = observer;
  }, []);

  // 언마운트(회의 이탈) 때 남은 관찰을 끊는다
  useEffect(() => () => observerRef.current?.disconnect(), []);

  return [ref, width] as const;
}

// 인원 수별 그리드 클래스 (최대 10명)
function getGridClass(count: number): string {
  if (count <= 1) return 'grid-cols-1 grid-rows-1';
  if (count === 2) return 'grid-cols-2 grid-rows-1';
  if (count <= 4) return 'grid-cols-2 grid-rows-2';
  if (count <= 6) return 'grid-cols-3 grid-rows-2';
  if (count <= 9) return 'grid-cols-3 grid-rows-3';
  return 'grid-cols-5 grid-rows-2'; // 10명
}

function findScreenShare(
  participants: (LocalParticipant | RemoteParticipant)[],
): { pub: TrackPublication; participant: LocalParticipant | RemoteParticipant } | null {
  for (const p of participants) {
    const pub = Array.from(p.getTrackPublications().values()).find(
      (t) => t.source === Track.Source.ScreenShare && t.track,
    );
    if (pub) return { pub, participant: p };
  }
  return null;
}

// 메인 회의 영역: 화면 공유 유무에 따라 그리드 레이아웃과 분할 레이아웃을 분기한다.
export function MeetingStage({
  participants,
}: {
  participants: (LocalParticipant | RemoteParticipant)[];
}) {
  const count = participants.length;
  const screenShare = findScreenShare(participants);
  const [stageRef, stageWidth] = useStageWidth();
  // 넓으면 공유 화면 옆에 열 / 좁으면 아래에 가로 배치 / 더 좁으면 프로필만
  const sideColumn = stageWidth >= remToPx(SIDE_COLUMN_MIN_REM);
  const showVideoStrip = stageWidth >= remToPx(VIDEO_STRIP_MIN_REM);

  // 공유 화면은 잘리면 내용이 사라지므로 박스를 트랙의 실제 비율에 맞춘다.
  // 참가자 카드(16:9 고정)와 달리 여기만 비율이 유동적이다.
  const [shareAspect, setShareAspect] = useState(16 / 9);
  const handleShareAspect = useCallback((ratio: number) => {
    setShareAspect((prev) => (Math.abs(prev - ratio) < 0.001 ? prev : ratio));
  }, []);

  if (screenShare) {
    return (
      <div
        ref={stageRef}
        className={`relative z-10 flex min-h-0 flex-1 gap-2 overflow-hidden p-3 ${
          sideColumn ? 'flex-row' : 'flex-col'
        }`}
      >
        {/* 큰 화면 (공유 화면) */}
        <div
          className="relative flex min-h-0 flex-1 items-center justify-center overflow-hidden"
          style={{ containerType: 'size' }}
        >
          {/*
            컨테이너 안에 들어가는 최대 크기의 "트랙 비율" 사각형.
            공유되는 모니터·창은 16:10, 4:3, 세로 등 무엇이든 되므로 16:9 로 고정하면
            영상 옆에 검은 여백이 남거나(contain) 화면이 잘린다(cover).
          */}
          <div
            className="bg-stage-video shadow-card relative overflow-hidden rounded-xl"
            style={{
              width: '100cqw',
              height: '100cqh',
              maxWidth: `calc(100cqh * ${shareAspect})`,
              maxHeight: `calc(100cqw / ${shareAspect})`,
            }}
          >
            <VideoTrack publication={screenShare.pub} onAspectChange={handleShareAspect} />
            <div className="bg-stage-overlay text-stage-on-dark absolute top-4 left-4 z-10 rounded-md px-2.5 py-1 text-xs font-medium">
              {screenShare.participant.identity}님의 화면 공유
            </div>
          </div>
        </div>
        {/* 나머지 참가자 (우측 열 · 하단 가로 배치 · 프로필만).
            래퍼에 overflow-hidden·rounded 를 두지 않는다 — 카드가 스스로 둥근 박스를 그리고,
            발화 outline 이 래퍼에 잘리면 안 된다 */}
        {sideColumn ? (
          <div className="custom-scrollbar flex w-64 shrink-0 flex-col gap-2 overflow-y-auto p-1">
            {participants.map((p) => (
              <div key={p.identity} className="relative aspect-video w-full">
                <div className="absolute inset-0">
                  <ParticipantCard participant={p} count={count} forceCameraOnly />
                </div>
              </div>
            ))}
          </div>
        ) : showVideoStrip ? (
          <div className="custom-scrollbar shrink-0 overflow-x-auto p-1">
            {/* w-max + mx-auto: 넘치지 않으면 가운데, 넘치면 왼쪽부터 스크롤된다.
                (부모에 justify-center 를 주면 넘칠 때 앞쪽 카드가 잘려 접근할 수 없다) */}
            <div className="mx-auto flex w-max gap-2">
              {participants.map((p) => (
                <div key={p.identity} className="relative h-22.5 w-40 shrink-0">
                  <div className="absolute inset-0">
                    <ParticipantCard participant={p} count={count} forceCameraOnly />
                  </div>
                </div>
              ))}
            </div>
          </div>
        ) : (
          <div className="flex shrink-0 flex-wrap items-center justify-center gap-3 px-1 py-2">
            {participants.map((p) => (
              <ParticipantAvatar key={p.identity} participant={p} />
            ))}
          </div>
        )}
      </div>
    );
  }

  return (
    <div
      className={`relative z-10 grid min-h-0 flex-1 gap-2 overflow-hidden p-3 ${getGridClass(count)} place-items-center`}
    >
      {participants.map((p) => (
        <ParticipantCard key={p.identity} participant={p} count={count} />
      ))}
      {participants.length === 0 && (
        <div className="col-span-full flex h-full items-center justify-center">
          <p className="text-text-muted text-sm">참가자를 기다리는 중...</p>
        </div>
      )}
    </div>
  );
}
