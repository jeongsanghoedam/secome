'use client';

import { TrackPublication } from 'livekit-client';
import { useEffect, useRef } from 'react';

// 비디오 트랙을 video 엘리먼트에 바인딩한다 (카메라 타일, 화면 공유 모두 사용)
export function VideoTrack({ publication }: { publication: TrackPublication }) {
  const ref = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    const track = publication.track;
    const el = ref.current;
    if (!track || !el) return;
    track.attach(el);
    return () => {
      track.detach(el);
    };
  }, [publication.track]);

  return <video ref={ref} autoPlay muted playsInline className="h-full w-full object-cover" />;
}
