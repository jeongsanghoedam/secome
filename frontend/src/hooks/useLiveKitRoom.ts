import { Room, RoomEvent, LocalParticipant, RemoteParticipant } from 'livekit-client';
import { useEffect, useRef, useState } from 'react';

import { API_BASE_PATH } from '@/lib/api';

interface JoinInfo {
  livekitUrl: string;
  accessToken: string;
  role: string;
}

export function useLiveKitRoom(meetingId: string) {
  const roomRef = useRef<Room | null>(null);
  const [joinInfo, setJoinInfo] = useState<JoinInfo | null>(null);
  const [participants, setParticipants] = useState<(LocalParticipant | RemoteParticipant)[]>([]);
  const [isMicOn, setIsMicOn] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [connected, setConnected] = useState(false);

  // 입장 API 호출 → Room 연결
  useEffect(() => {
    let cancelled = false;
    const token = document.cookie.split('accessToken=')[1]?.split(';')[0];

    fetch(`${API_BASE_PATH}/api/meetings/${meetingId}/join`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}` },
    })
      .then((r) => r.json())
      .then(async (info: JoinInfo) => {
        if (cancelled) return;
        setJoinInfo(info);

        const room = new Room();
        roomRef.current = room;

        const updateParticipants = () => {
          setParticipants([room.localParticipant, ...Array.from(room.remoteParticipants.values())]);
        };

        room
          .on(RoomEvent.ParticipantConnected, updateParticipants)
          .on(RoomEvent.ParticipantDisconnected, updateParticipants)
          .on(RoomEvent.TrackSubscribed, updateParticipants)
          .on(RoomEvent.TrackUnsubscribed, updateParticipants)
          .on(RoomEvent.Connected, () => {
            setConnected(true);
            updateParticipants();
          })
          .on(RoomEvent.Disconnected, () => setConnected(false));

        try {
          await room.connect(info.livekitUrl, info.accessToken);
          await room.localParticipant.setMicrophoneEnabled(true);
        } catch (e) {
          setError('회의 연결에 실패했습니다.');
        }
      })
      .catch(() => setError('회의 입장 API 호출 실패'));

    return () => {
      cancelled = true;
      roomRef.current?.disconnect();
    };
  }, [meetingId]);

  const toggleMic = () => {
    const room = roomRef.current;
    if (!room) return;
    const next = !isMicOn;
    room.localParticipant.setMicrophoneEnabled(next);
    setIsMicOn(next);
  };

  const leave = () => {
    roomRef.current?.disconnect();
  };

  return { connected, participants, isMicOn, toggleMic, leave, error, joinInfo };
}
