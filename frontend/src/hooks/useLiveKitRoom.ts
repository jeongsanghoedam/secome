import { useQueryClient } from '@tanstack/react-query';
import {
  DisconnectReason,
  LocalParticipant,
  RemoteParticipant,
  Room,
  RoomEvent,
} from 'livekit-client';
import { useEffect, useRef, useState, useCallback } from 'react';

import { CONNECTED_MEMBERS_QUERY_KEY } from '@/hooks/useConnectedMembers';
import { MEETINGS_QUERY_KEY, MEETING_DETAIL_QUERY_KEY, MeetingRole } from '@/hooks/useMeetings';
import { SESSIONS_QUERY_KEY } from '@/hooks/useMeetingSessions';
import { SESSION_PROGRESS_QUERY_KEY } from '@/hooks/useSessionProgress';
import { TRANSCRIPT_QUERY_KEY } from '@/hooks/useTranscript';
import { ApiError, api } from '@/lib/api';
import { requestNotificationPermission, useJobWatchStore } from '@/store/useJobWatchStore';

export interface JoinInfo {
  meetingId: number;
  livekitUrl: string;
  accessToken: string;
  role: MeetingRole;
}

interface UseLiveKitRoomOptions {
  /** 회의 종료 시 무효화·완료 알림에 필요하다 */
  projectId?: string;
  meetingTitle?: string;
  initialMic?: boolean;
  initialCam?: boolean;
  /** reason 으로 끊긴 사유를 준다 — ROOM_DELETED(호스트가 회의 종료)와 자진 퇴장을 구분할 수 있다 */
  onDisconnected?: (reason?: DisconnectReason) => void;
}

export function useLiveKitRoom(
  meetingId: string,
  {
    projectId,
    meetingTitle,
    initialMic = true,
    initialCam = false,
    onDisconnected,
  }: UseLiveKitRoomOptions = {},
) {
  const queryClient = useQueryClient();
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
      // 조회는 팀원 전체에 열려 있어 초대받지 않은 사람도 이 URL 로 바로 들어올 수 있다 —
      // 그때 서버가 주는 403 을 "왜 못 들어가는지"로 바꿔 말해 준다.
      .catch((err) =>
        setError(
          err instanceof ApiError && err.status === 403
            ? '초대받지 않은 회의입니다. 호스트에게 초대를 요청해주세요.'
            : '회의 입장에 실패했습니다.',
        ),
      );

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
    // 사용자 클릭 안에서만 권한을 물을 수 있다 — 종료 후 STT 완료 알림에 쓴다
    requestNotificationPermission();
    await api.post(`/api/meetings/${meetingId}/end`);

    // 종료 한 번에 이 회의의 서버 상태가 통째로 바뀐다:
    // 목록에서 빠지고(→ ended 목록에 들어가고), 상태가 ENDED 가 되고, 세션이 정리되고,
    // 녹음 변환(STT)이 시작된다. 회의 목록 키는 ended 목록의 접두사라 함께 덮인다.
    queryClient.invalidateQueries({ queryKey: MEETING_DETAIL_QUERY_KEY(meetingId) });
    queryClient.invalidateQueries({ queryKey: SESSIONS_QUERY_KEY(meetingId) });
    queryClient.invalidateQueries({ queryKey: SESSION_PROGRESS_QUERY_KEY(meetingId) });
    queryClient.invalidateQueries({ queryKey: TRANSCRIPT_QUERY_KEY(meetingId) });
    queryClient.invalidateQueries({ queryKey: CONNECTED_MEMBERS_QUERY_KEY(meetingId) });
    if (projectId) {
      queryClient.invalidateQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
      // 대화 로그 변환은 회의가 끝난 뒤 한참 걸린다 — 전역 워처가 완료를 알린다
      useJobWatchStore
        .getState()
        .watch({ type: 'transcript', projectId, meetingId, label: meetingTitle });
    }

    roomRef.current?.disconnect();
  }, [meetingId, projectId, meetingTitle, queryClient]);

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
