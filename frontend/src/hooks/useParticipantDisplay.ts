import { LocalParticipant, RemoteParticipant } from 'livekit-client';
import { useParams } from 'next/navigation';
import { useEffect, useState } from 'react';

import { useConnectedMembers } from '@/hooks/useConnectedMembers';

type Participant = LocalParticipant | RemoteParticipant;

/** LiveKit 이 내부적으로 갱신하는 audioLevel 을 일정 주기로 읽어 발화 여부를 판단한다. */
export function useSpeakingThreshold(participant: Participant, threshold: number = 0.05) {
  const [isLoud, setIsLoud] = useState(false);

  useEffect(() => {
    const interval = setInterval(() => {
      setIsLoud(participant.isSpeaking && participant.audioLevel > threshold);
    }, 150);
    return () => clearInterval(interval);
  }, [participant, threshold]);

  return isLoud;
}

/**
 * 참가자의 표시 정보. identity 는 memberId 라 그대로 보여주면 숫자가 뜬다 —
 * 접속자 조회로 이름·사진을 채운다. 아직 응답이 오지 않았거나 방금 들어와 목록에 없으면
 * identity 로 버틴다. 참가자마다 호출해도 쿼리 키가 같아 요청은 1건으로 합쳐진다.
 */
export function useParticipantProfile(participant: Participant) {
  const { meetingId } = useParams<{ meetingId: string }>();
  const { data: connected } = useConnectedMembers(meetingId);
  const connectedMember = connected?.connectedMembers.find(
    (member) => String(member.memberId) === participant.identity,
  );

  // 접속자를 찾았으면 프로필이 비어 있어도(탈퇴 등 name·email null) 코드베이스 공통 폴백을 따른다.
  const displayName = connectedMember
    ? connectedMember.name || connectedMember.email || '이름 없음'
    : (participant.identity ?? '알 수 없음');

  return {
    displayName,
    profileUrl: connectedMember?.profileUrl,
    initial: (displayName[0] ?? '?').toUpperCase(),
  };
}
