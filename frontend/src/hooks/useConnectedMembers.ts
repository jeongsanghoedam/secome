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
  // 탈퇴 등으로 프로필을 못 찾으면 백엔드가 세 필드를 null 로 내려준다 (ConnectedMemberService.withProfile).
  name: string | null;
  email: string | null;
  /** 와이어 필드명이 profileUrl 이다 (ProjectMember 는 profileImageUrl). */
  profileUrl: string | null;
}

export interface ConnectedMembersResponse {
  connectedMembers: ConnectedParticipant[];
}

export const CONNECTED_MEMBERS_QUERY_KEY = (meetingId: string | number) => [
  'connected-members',
  String(meetingId),
];

/**
 * 회의에 지금 접속해 있는 사람들.
 *
 * `live` 는 **입장 전 대기 화면**만 켠다(누가 들어왔는지 지켜보는 곳). 회의방 안에서는
 * 타일의 생성·소멸을 LiveKit 이벤트가 처리하고 이 응답은 이름·프로필 조회에만 쓰이므로,
 * 회의 내내 5초 폴링을 돌릴 이유가 없다.
 */
export const useConnectedMembers = (
  meetingId: string | undefined,
  { live = false }: { live?: boolean } = {},
) => {
  return useQuery({
    queryKey: CONNECTED_MEMBERS_QUERY_KEY(meetingId ?? ''),
    queryFn: () =>
      api.get<ConnectedMembersResponse>(`/api/meetings/${meetingId}/connected-members`),
    enabled: !!meetingId,
    refetchInterval: live ? 5_000 : false,
  });
};
