import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { toast } from '@/components/common';
import { ApiError, api } from '@/lib/api';

/**
 * 회의는 남이 만들고 취소하고 끝낸다 — 전역 포커스 갱신만으로는 화면을 켜 둔 채
 * 회의 시작을 기다리는 동안(엔트리 페이지) 상태 변화를 놓친다.
 */
const MEETING_POLL_MS = 30_000;

// 백엔드 meeting/domain/ParticipantRole.java 와 1:1 대응
export type MeetingRole = 'HOST' | 'PARTICIPANT';

// 백엔드 meeting/application/MeetingDetailResult.status() 가 만들어 내는 값이 전부다.
// 엔티티 필드가 아니라 취소·종료 여부에서 파생되므로 그쪽이 바뀌면 여기도 같이 봐야 한다.
export type MeetingStatus = 'SCHEDULED' | 'ENDING' | 'ENDED' | 'CANCELED';

export interface Meeting {
  id: number;
  title: string;
  startAt: string;
  totalDurationMinutes: number;
  hostName: string;
  participantCount: number;
  topics: string[];
}

export const MEETINGS_QUERY_KEY = (projectId: string | number) => ['meetings', String(projectId)];

/**
 * 프로젝트의 예정·진행 중 회의.
 *
 * **먼저 시작하는 회의가 앞에 온다** — 목록의 뜻이 "다음에 할 일"이라 화면마다 다시 정렬할
 * 이유가 없다. 여기서 한 번 맞춰 두면 사이드바·대시보드가 같은 순서를 본다.
 */
export const useMeetings = (projectId: string | undefined) => {
  return useQuery({
    queryKey: MEETINGS_QUERY_KEY(projectId ?? ''),
    queryFn: async () => {
      const meetings = await api.get<Meeting[]>(`/api/projects/${projectId}/meetings`);
      return [...meetings].sort((a, b) => Date.parse(a.startAt) - Date.parse(b.startAt));
    },
    enabled: !!projectId,
    refetchInterval: MEETING_POLL_MS,
  });
};

export interface MeetingParticipant {
  memberId: number;
  name: string;
  role: MeetingRole;
  profileImageUrl?: string;
}

export interface MeetingDetail {
  id: number;
  projectId: number;
  title: string;
  startAt: string;
  status: MeetingStatus;
  endedAt: string | null;
  hostId: number;
  hostName: string;
  participants: MeetingParticipant[];
}

export const MEETING_DETAIL_QUERY_KEY = (meetingId: string | number) => [
  'meeting',
  String(meetingId),
];

export const useMeetingDetail = (meetingId: string | undefined) => {
  return useQuery({
    queryKey: MEETING_DETAIL_QUERY_KEY(meetingId ?? ''),
    queryFn: () => api.get<MeetingDetail>(`/api/meetings/${meetingId}`),
    enabled: !!meetingId,
    // status(SCHEDULED→ENDING→ENDED→CANCELED)와 참가자가 남의 손에 바뀐다
    refetchInterval: MEETING_POLL_MS,
  });
};

function cancelErrorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) return '회의 취소에 실패했습니다.';
  switch (error.status) {
    case 403:
      return '호스트만 회의를 취소할 수 있습니다.';
    case 409:
      return '이미 종료 절차가 시작되었거나 종료/취소된 회의입니다.';
    case 412:
      return '다른 요청과 충돌했습니다. 새로고침 후 다시 시도해주세요.';
    default:
      return '회의 취소에 실패했습니다.';
  }
}

/**
 * 회의 취소. 캐시 무효화와 오류 안내를 훅이 책임진다 —
 * 호출부에 맡기면 두 번째 호출부가 조용히 누락된다.
 */
export const useCancelMeeting = (projectId: string | undefined) => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (meetingId: string | number) =>
      api.post<{ meetingId: number; status: string; canceledAt: string }>(
        `/api/meetings/${meetingId}/cancel`,
      ),
    onSuccess: (_, meetingId) => {
      // 상세(취소 배지)와 목록을 함께 무효화해 화면 상태를 즉시 맞춘다
      queryClient.invalidateQueries({ queryKey: MEETING_DETAIL_QUERY_KEY(meetingId) });
      if (projectId) {
        queryClient.invalidateQueries({ queryKey: MEETINGS_QUERY_KEY(projectId) });
      }
      toast.success('회의가 취소되었습니다.');
    },
    onError: (error) => toast.error(cancelErrorMessage(error)),
  });
};
