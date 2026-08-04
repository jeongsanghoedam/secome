'use client';

import { RemoteAudioTrack, Room, RoomEvent } from 'livekit-client';
import { useCallback, useEffect, useState } from 'react';

/**
 * 원격 참가자의 오디오 트랙 목록과 재생 가능 여부.
 *
 * livekit-client 는 구독한 오디오를 스스로 재생하지 않는다 — 트랙을 미디어 엘리먼트에
 * 붙여야 비로소 소리가 난다. 반면 발화 표시(`isSpeaking`)는 서버가 시그널링으로 내려주는
 * 값이라 재생 여부와 무관하게 동작하므로, 붙이는 걸 빠뜨리면 "말하는 건 보이는데 안 들리는"
 * 상태가 된다. 실제로 그래서 이 훅이 생겼다.
 *
 * 로컬 참가자는 대상이 아니다 (자기 목소리가 되돌아온다).
 */
export function useRemoteAudio(room: Room | null) {
  const [tracks, setTracks] = useState<RemoteAudioTrack[]>([]);
  // 브라우저가 자동재생을 막았는지. 막히면 사용자 제스처로 startAudio() 를 불러야 한다.
  const [canPlayback, setCanPlayback] = useState(true);

  useEffect(() => {
    // 방을 떠나면(퇴장·회의 전환) 이전 방의 트랙은 이미 죽어 있다. 붙여 둔 채로 두지 않는다.
    if (!room) {
      setTracks([]);
      setCanPlayback(true);
      return;
    }

    const syncTracks = () => {
      const next: RemoteAudioTrack[] = [];
      room.remoteParticipants.forEach((participant) => {
        participant.trackPublications.forEach((publication) => {
          // 마이크와 화면 공유 오디오를 모두 포함한다 (source 가 아니라 종류로 거른다).
          if (publication.track instanceof RemoteAudioTrack) next.push(publication.track);
        });
      });
      setTracks(next);
    };

    const syncPlayback = () => setCanPlayback(room.canPlaybackAudio);

    // 이 훅이 붙기 전에 구독이 끝난 트랙이 있을 수 있어 현재 상태를 먼저 읽는다.
    syncTracks();
    syncPlayback();

    room
      .on(RoomEvent.Connected, syncTracks)
      .on(RoomEvent.TrackSubscribed, syncTracks)
      .on(RoomEvent.TrackUnsubscribed, syncTracks)
      .on(RoomEvent.ParticipantDisconnected, syncTracks)
      .on(RoomEvent.AudioPlaybackStatusChanged, syncPlayback);

    return () => {
      room
        .off(RoomEvent.Connected, syncTracks)
        .off(RoomEvent.TrackSubscribed, syncTracks)
        .off(RoomEvent.TrackUnsubscribed, syncTracks)
        .off(RoomEvent.ParticipantDisconnected, syncTracks)
        .off(RoomEvent.AudioPlaybackStatusChanged, syncPlayback);
    };
  }, [room]);

  const startAudio = useCallback(async () => {
    try {
      await room?.startAudio();
    } catch {
      // 여전히 막혀 있으면 AudioPlaybackStatusChanged 가 상태를 그대로 유지시킨다
    }
  }, [room]);

  return { tracks, canPlayback, startAudio };
}
