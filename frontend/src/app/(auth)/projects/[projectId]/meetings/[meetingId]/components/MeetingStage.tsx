'use client';

import { LocalParticipant, RemoteParticipant, Track, TrackPublication } from 'livekit-client';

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

  if (screenShare) {
    return (
      <div className="flex flex-1 flex-col lg:flex-row gap-2 p-3 overflow-hidden min-h-0 relative z-10">
        {/* 큰 화면 (공유 화면) */}
        <div
          className="flex-1 overflow-hidden relative flex items-center justify-center min-h-0"
          style={{ containerType: 'size' }}
        >
          <div
            className="bg-stage-video shadow-card relative flex items-center justify-center overflow-hidden rounded-xl"
            style={{
              width: '100cqw',
              height: '100cqh',
              maxWidth: 'calc(100cqh * 16 / 9)',
              maxHeight: 'calc(100cqw * 9 / 16)',
            }}
          >
            <VideoTrack publication={screenShare.pub} />
            <div className="bg-stage-overlay text-stage-on-dark absolute top-4 left-4 z-10 rounded-md px-2.5 py-1 text-xs font-medium">
              {screenShare.participant.identity}님의 화면 공유
            </div>
          </div>
        </div>
        {/* 나머지 참가자 목록 (우측 또는 하단) */}
        <div className="flex lg:flex-col gap-2 overflow-x-auto lg:overflow-y-auto lg:w-64 shrink-0 custom-scrollbar p-1">
          {participants.map((p) => (
            <div
              key={p.identity}
              className="w-40 h-[90px] lg:w-full lg:h-auto lg:aspect-video shrink-0 relative rounded-xl overflow-hidden"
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
      className={`grid flex-1 gap-2 p-3 min-h-0 overflow-hidden relative z-10 ${getGridClass(count)} place-items-center`}
    >
      {participants.map((p) => (
        <ParticipantCard key={p.identity} participant={p} count={count} />
      ))}
      {participants.length === 0 && (
        <div className="flex items-center justify-center col-span-full h-full">
          <p className="text-text-muted text-sm">참가자를 기다리는 중...</p>
        </div>
      )}
    </div>
  );
}
