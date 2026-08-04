import { useQuery, useMutation } from '@tanstack/react-query';

import { api } from '@/lib/api';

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

export const useMeetings = (projectId: string | undefined) => {
  return useQuery({
    queryKey: MEETINGS_QUERY_KEY(projectId ?? ''),
    queryFn: () => api.get<Meeting[]>(`/api/projects/${projectId}/meetings`),
    enabled: !!projectId,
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

export const useMeetingDetail = (meetingId: string | undefined) => {
  return useQuery({
    queryKey: ['meeting', meetingId],
    queryFn: () => api.get<MeetingDetail>(`/api/meetings/${meetingId}`),
    enabled: !!meetingId,
  });
};

export const useCancelMeeting = () => {
  return useMutation({
    mutationFn: (meetingId: string | number) => 
      api.post<{ meetingId: number; status: string; canceledAt: string }>(`/api/meetings/${meetingId}/cancel`),
  });
};
