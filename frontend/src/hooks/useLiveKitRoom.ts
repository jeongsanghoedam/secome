import {
  DisconnectReason,
  LocalParticipant,
  RemoteParticipant,
  Room,
  RoomEvent,
} from 'livekit-client';
import { useEffect, useRef, useState, useCallback } from 'react';

import { MeetingRole } from '@/hooks/useMeetings';
import { api } from '@/lib/api';

export interface JoinInfo {
  meetingId: number;
  livekitUrl: string;
  accessToken: string;
  role: MeetingRole;
}

interface UseLiveKitRoomOptions {
  initialMic?: boolean;
  initialCam?: boolean;
  /** reason 으로 끊긴 사유를 준다 — ROOM_DELETED(호스트가 회의 종료)와 자진 퇴장을 구분할 수 있다 */
  onDisconnected?: (reason?: DisconnectReason) => void;
}

export function useLiveKitRoom(
  meetingId: string,
  { initialMic = true, initialCam = false, onDisconnected }: UseLiveKitRoomOptions = {},
) {
  const roomRef = useRef<Room | null>(null);
  // 데이터 채널(인스턴트 메시지)처럼 Room 객체를 직접 다뤄야 하는 기능에 넘겨주기 위한 상태.
  // ref 는 변경이 렌더에 반영되지 않아 훅 사이로 전달할 수 없다.
  const [activeRoom, setActiveRoom] = useState<Room | null>(null);
  const [joinInfo, setJoinInfo] = useState<JoinInfo | null>(null);
  const [participants, setParticipants] = useState<(LocalParticipant | RemoteParticipant)[]>([]);
  const [isMicOn, setIsMicOn] = useState(initialMic);
  const [isCamOn, setIsCamOn] = useState(initialCam);
  const [isScreenSharing, setIsScreenSharing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    let cancelled = false;

    api
      .post<JoinInfo>(`/api/meetings/${meetingId}/join`)
      .then(async (info) => {
        if (cancelled) return;
        setJoinInfo(info);

        const room = new Room();
        roomRef.current = room;
        setActiveRoom(room);

        const updateParticipants = () => {
          setParticipants([room.localParticipant, ...Array.from(room.remoteParticipants.values())]);
        };

        room
          .on(RoomEvent.ParticipantConnected, updateParticipants)
          .on(RoomEvent.ParticipantDisconnected, updateParticipants)
          .on(RoomEvent.TrackSubscribed, updateParticipants)
          .on(RoomEvent.TrackUnsubscribed, updateParticipants)
          .on(RoomEvent.LocalTrackPublished, updateParticipants)
          .on(RoomEvent.LocalTrackUnpublished, updateParticipants)
          .on(RoomEvent.Connected, () => {
            setConnected(true);
            updateParticipants();
          })
          .on(RoomEvent.Disconnected, (reason) => {
            setConnected(false);
            if (!cancelled) onDisconnected?.(reason);
          });

        try {
          await room.connect(info.livekitUrl, info.accessToken);
        } catch {
          setError('회의 연결에 실패했습니다.');
          return;
        }

        // 장치 활성화 실패(권한 거부 등)는 회의 진행을 막지 않는다 — 상태만 실제와 맞춘다
        try {
          await room.localParticipant.setMicrophoneEnabled(initialMic);
        } catch {
          setIsMicOn(false);
        }
        try {
          await room.localParticipant.setCameraEnabled(initialCam);
        } catch {
          setIsCamOn(false);
        }
      })
      .catch(() => setError('회의 입장 API 호출 실패'));

    return () => {
      cancelled = true;
      roomRef.current?.disconnect();
      setActiveRoom(null);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [meetingId]);

  const toggleMic = useCallback(async () => {
    const room = roomRef.current;
    if (!room) return;
    const next = !isMicOn;
    try {
      await room.localParticipant.setMicrophoneEnabled(next);
      setIsMicOn(next);
    } catch {
      // 권한 거부 등으로 실패하면 상태를 바꾸지 않는다
    }
  }, [isMicOn]);

  const toggleCamera = useCallback(async () => {
    const room = roomRef.current;
    if (!room) return;
    const next = !isCamOn;
    try {
      await room.localParticipant.setCameraEnabled(next);
      setIsCamOn(next);
    } catch {
      // 권한 거부 등으로 실패하면 상태를 바꾸지 않는다
    }
  }, [isCamOn]);

  const toggleScreenShare = useCallback(async () => {
    const room = roomRef.current;
    if (!room) return;
    if (isScreenSharing) {
      await room.localParticipant.setScreenShareEnabled(false);
      setIsScreenSharing(false);
    } else {
      try {
        await room.localParticipant.setScreenShareEnabled(true);
        setIsScreenSharing(true);
      } catch {
        setIsScreenSharing(false);
      }
    }
  }, [isScreenSharing]);

  const leave = useCallback(() => {
    roomRef.current?.disconnect();
  }, []);

  const endMeeting = useCallback(async () => {
    await api.post(`/api/meetings/${meetingId}/end`);
    roomRef.current?.disconnect();
  }, [meetingId]);

  return {
    room: activeRoom,
    connected,
    participants,
    isMicOn,
    isCamOn,
    isScreenSharing,
    toggleMic,
    toggleCamera,
    toggleScreenShare,
    leave,
    endMeeting,
    error,
    joinInfo,
    role: joinInfo?.role ?? null,
  };
}
