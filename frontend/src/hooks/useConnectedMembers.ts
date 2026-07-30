import { useQuery } from '@tanstack/react-query';

import { MeetingRole } from '@/hooks/useMeetings';
import { api } from '@/lib/api';

export interface ConnectedParticipant {
  participantId: number;
  memberId: number;
  role: MeetingRole;
  micEnabled: boolean;
  camEnabled: boolean;
  connectedAt: string;
  name: string;
  /** 와이어 필드명이 profileUrl 이다 (ProjectMember 는 profileImageUrl). */
  profileUrl?: string | null;
}

export interface ConnectedMembersResponse {
  connectedMembers: ConnectedParticipant[];
}

export const CONNECTED_MEMBERS_QUERY_KEY = (meetingId: string | number) => [
  'connected-members',
  String(meetingId),
];

export const useConnectedMembers = (meetingId: string | undefined) => {
  return useQuery({
    queryKey: CONNECTED_MEMBERS_QUERY_KEY(meetingId ?? ''),
    queryFn: () =>
      api.get<ConnectedMembersResponse>(`/api/meetings/${meetingId}/connected-members`),
    enabled: !!meetingId,
    refetchInterval: 5000,
  });
};
