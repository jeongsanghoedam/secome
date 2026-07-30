'use client';

import { RemoteAudioTrack, Room } from 'livekit-client';
import { Volume2 } from 'lucide-react';
import { useEffect, useRef } from 'react';

import { Button } from '@/components/common';
import { useRemoteAudio } from '@/hooks/useRemoteAudio';

/** 오디오 트랙 하나를 audio 엘리먼트에 바인딩한다 (VideoTrack 의 소리 버전). */
function RemoteAudio({ track }: { track: RemoteAudioTrack }) {
  const ref = useRef<HTMLAudioElement>(null);

  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    track.attach(el);
    return () => {
      track.detach(el);
    };
  }, [track]);

  return <audio ref={ref} autoPlay />;
}

/**
 * 회의 방의 소리를 담당한다. 참가자 카드가 아니라 **방 단위로 한 번만** 마운트한다 —
 * 카드는 화면 공유 유무에 따라 붙었다 떨어졌다 하는데(MeetingStage 참고), 거기에 오디오를
 * 묶으면 레이아웃이 바뀔 때마다 소리가 끊긴다.
 *
 * 자동재생이 막힌 경우(제스처 없이 회의 방으로 바로 진입한 경우 등)에는 버튼을 띄운다.
 * 이건 클릭 없이는 풀 수 없는 브라우저 정책이라 UI 가 필요하다.
 */
export function RoomAudio({ room }: { room: Room | null }) {
  const { tracks, canPlayback, startAudio } = useRemoteAudio(room);

  return (
    <>
      {tracks.map((track) => (
        <RemoteAudio key={track.sid} track={track} />
      ))}

      {!canPlayback && (
        <div className="absolute inset-x-0 top-4 z-30 flex justify-center">
          <Button variant="primary" size="sm" className="gap-1.5" onClick={startAudio}>
            <Volume2 size={14} />
            소리 켜기
          </Button>
        </div>
      )}
    </>
  );
}
