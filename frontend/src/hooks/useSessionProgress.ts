'use client';

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Room, RoomEvent, type TextStreamHandler } from 'livekit-client';
import { useCallback, useEffect } from 'react';

import { toast } from '@/components/common';
import { SESSIONS_QUERY_KEY, Session } from '@/hooks/useMeetingSessions';
import { ApiError, api } from '@/lib/api';
import { decodePacket } from '@/lib/meetingChatProtocol';
import { SESSION_SYNC_TOPIC, SessionSignal, sessionSignalSchema } from '@/lib/sessionSyncProtocol';

export interface SessionProgress {
  serverNow: string;
  total: number;
  currentOrder: number | null;
  nextOrder: number | null;
  current: Session | null;
  next: Session | null;
  /**
   * 서버 시각 - 클라이언트 시각 (ms). 타이머는 `Date.now() + serverOffsetMs` 로 계산해야
   * 사용자 PC 시계가 밀려 있어도 경과 시간이 음수로 찍히지 않는다.
   */
  serverOffsetMs: number;
}

export const SESSION_PROGRESS_QUERY_KEY = (meetingId: string | number) => [
  'sessionProgress',
  String(meetingId),
];

const START_END_ERRORS: Record<string, string> = {
  AUTH_005: '호스트만 세션을 진행할 수 있습니다.',
  MEETING_013: '세션을 찾을 수 없습니다.',
  MEETING_014: '이전 세션이 아직 종료되지 않았습니다.',
  MEETING_015: '이미 시작되었거나 종료된 세션입니다.',
};

/**
 * 회의의 현재 진행 상태(현재/다음 세션)와 세션 시작·종료.
 *
 * 실시간 반영: 시작/종료에 성공한 클라이언트가 LiveKit 데이터 채널로 신호를 쏘고,
 * 받은 쪽은 서버에서 다시 가져온다(신호는 트리거일 뿐, 권위는 항상 서버).
 * 신호 유실은 60초 폴링과 재연결 시 invalidate 가 흡수한다.
 */
export function useSessionProgress(meetingId: string, room: Room | null, connected: boolean) {
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: SESSION_PROGRESS_QUERY_KEY(meetingId),
    queryFn: async (): Promise<SessionProgress> => {
      const data = await api.get<Omit<SessionProgress, 'serverOffsetMs'>>(
        `/api/meetings/${meetingId}/sessions/progress`,
      );
      return { ...data, serverOffsetMs: Date.parse(data.serverNow) - Date.now() };
    },
    enabled: !!meetingId,
    refetchInterval: 60_000,
  });

  const invalidate = useCallback(() => {
    queryClient.invalidateQueries({ queryKey: SESSION_PROGRESS_QUERY_KEY(meetingId) });
    queryClient.invalidateQueries({ queryKey: SESSIONS_QUERY_KEY(meetingId) });
  }, [queryClient, meetingId]);

  // ── 수신: 다른 참가자의 시작/종료 신호 ────────────────────────
  useEffect(() => {
    if (!room || !connected) return;

    const handler: TextStreamHandler = async (reader) => {
      try {
        if (decodePacket(sessionSignalSchema, await reader.readAll())) invalidate();
      } catch {
        // 스트림이 끊긴 경우 — 폴링이 따라잡는다
      }
    };

    room.registerTextStreamHandler(SESSION_SYNC_TOPIC, handler);
    room.on(RoomEvent.Reconnected, invalidate);
    return () => {
      room.unregisterTextStreamHandler(SESSION_SYNC_TOPIC);
      room.off(RoomEvent.Reconnected, invalidate);
    };
  }, [room, connected, invalidate]);

  // ── 시작/종료 ────────────────────────────────────────────────
  const mutation = useMutation({
    mutationFn: ({ sessionId, action }: { sessionId: number; action: 'start' | 'end' }) =>
      api.post<Session>(`/api/meetings/${meetingId}/sessions/${sessionId}/${action}`),
    onSuccess: (_, { sessionId, action }) => {
      invalidate();
      // LiveKit 은 자기가 보낸 데이터를 되돌려주지 않으므로 위 invalidate 가 내 화면을 맡는다.
      const signal: SessionSignal = {
        kind: action === 'start' ? 'started' : 'ended',
        sessionId,
      };
      room?.localParticipant
        .sendText(JSON.stringify(signal), { topic: SESSION_SYNC_TOPIC })
        .catch(() => {
          // 전송 실패해도 다른 참가자는 폴링으로 따라잡는다
        });
    },
    onError: (err) => {
      const message = err instanceof ApiError && err.code ? START_END_ERRORS[err.code] : undefined;
      toast.error(message ?? '세션 상태를 변경하지 못했습니다.');
      // 409 는 대개 다른 곳에서 먼저 진행된 경우다 — 서버 상태로 화면을 되돌린다
      invalidate();
    },
  });

  const startSession = (sessionId: number) => mutation.mutate({ sessionId, action: 'start' });
  const endSession = (sessionId: number) => mutation.mutate({ sessionId, action: 'end' });

  return { ...query, startSession, endSession, isMutating: mutation.isPending };
}
