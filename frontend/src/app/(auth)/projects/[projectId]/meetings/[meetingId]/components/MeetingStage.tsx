'use client';

import { LocalParticipant, RemoteParticipant, Track, TrackPublication } from 'livekit-client';
import { useCallback, useState } from 'react';

import { ParticipantCard } from './ParticipantCard';
import { VideoTrack } from './VideoTrack';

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

  // 공유 화면은 잘리면 내용이 사라지므로 박스를 트랙의 실제 비율에 맞춘다.
  // 참가자 카드(16:9 고정)와 달리 여기만 비율이 유동적이다.
  const [shareAspect, setShareAspect] = useState(16 / 9);
  const handleShareAspect = useCallback((ratio: number) => {
    setShareAspect((prev) => (Math.abs(prev - ratio) < 0.001 ? prev : ratio));
  }, []);

  if (screenShare) {
    return (
      <div className="relative z-10 flex min-h-0 flex-1 flex-col gap-2 overflow-hidden p-3 lg:flex-row">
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
        {/* 나머지 참가자 목록 (우측 또는 하단).
            래퍼에 overflow-hidden·rounded 를 두지 않는다 — 카드가 스스로 둥근 박스를 그리고,
            발화 outline 이 래퍼에 잘리면 안 된다 */}
        <div className="custom-scrollbar flex shrink-0 gap-2 overflow-x-auto p-1 lg:w-64 lg:flex-col lg:overflow-y-auto">
          {participants.map((p) => (
            <div
              key={p.identity}
              className="relative h-[90px] w-40 shrink-0 lg:aspect-video lg:h-auto lg:w-full"
            >
              <div className="absolute inset-0">
                <ParticipantCard participant={p} count={count} forceCameraOnly />
              </div>
            </div>
          ))}
        </div>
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
