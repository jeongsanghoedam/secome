'use client';

import { TrackPublication } from 'livekit-client';
import { useEffect, useRef } from 'react';

/**
 * 비디오 트랙을 video 엘리먼트에 바인딩한다 (카메라 타일, 화면 공유 모두 사용).
 *
 * 영상은 항상 박스를 꽉 채운다(object-cover). 박스 비율과 트랙 비율이 어긋나면
 * 잘려 나가되 빈 공간은 생기지 않으므로, 뒤에 있는 타일 배경이 검게 비칠 일이 없다.
 * 박스 크기는 부모가 정한다.
 *
 * onAspectChange 를 주면 트랙의 실제 가로/세로 비를 알려준다. 잘림이 곤란한 화면
 * 공유에서 박스를 트랙 비율에 맞추는 데 쓴다 (화면 공유는 창 크기에 따라 해상도가
 * 바뀌므로 loadedmetadata 만이 아니라 resize 도 본다).
 */
export function VideoTrack({
  publication,
  onAspectChange,
  mirror = false,
}: {
  publication: TrackPublication;
  onAspectChange?: (ratio: number) => void;
  /** 좌우 반전(거울 모드). 내 카메라 전용 — 화면 공유·상대 영상에는 쓰지 않는다 */
  mirror?: boolean;
}) {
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

  useEffect(() => {
    const el = ref.current;
    if (!el || !onAspectChange) return;

    const report = () => {
      if (el.videoWidth > 0 && el.videoHeight > 0) {
        onAspectChange(el.videoWidth / el.videoHeight);
      }
    };

    report();
    el.addEventListener('loadedmetadata', report);
    el.addEventListener('resize', report);
    return () => {
      el.removeEventListener('loadedmetadata', report);
      el.removeEventListener('resize', report);
    };
  }, [onAspectChange, publication.track]);

  return (
    <video
      ref={ref}
      autoPlay
      muted
      playsInline
      className={`h-full w-full object-cover ${mirror ? '-scale-x-100' : ''}`}
    />
  );
}
