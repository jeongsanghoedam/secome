import { useQuery, useMutation } from '@tanstack/react-query';

import { api } from '@/lib/api';

// 백엔드 meeting/domain/ParticipantRole.java 와 1:1 대응
export type MeetingRole = 'HOST' | 'PARTICIPANT';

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
  role: string;
  profileImageUrl?: string;
}

export interface MeetingDetail {
  id: number;
  projectId: number;
  title: string;
  startAt: string;
  status: string;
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
