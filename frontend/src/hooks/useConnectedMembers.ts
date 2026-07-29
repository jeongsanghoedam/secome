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
}

export interface ConnectedMembersResponse {
  participants: ConnectedParticipant[];
}

export const CONNECTED_MEMBERS_QUERY_KEY = (meetingId: string | number) => [
  'connected-members',
  String(meetingId),
];

export const useConnectedMembers = (meetingId: string | undefined) => {
  return useQuery({
    queryKey: CONNECTED_MEMBERS_QUERY_KEY(meetingId ?? ''),
    queryFn: () => api.get<ConnectedMembersResponse>(`/api/meetings/${meetingId}/connected-member`),
    enabled: !!meetingId,
    refetchInterval: 5000,
  });
};
