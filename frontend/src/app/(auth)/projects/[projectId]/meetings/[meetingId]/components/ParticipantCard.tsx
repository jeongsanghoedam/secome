'use client';

import { LocalParticipant, RemoteParticipant, Track } from 'livekit-client';
import { MicOff } from 'lucide-react';
import { useParams } from 'next/navigation';
import { useEffect, useState } from 'react';

import { useConnectedMembers } from '@/hooks/useConnectedMembers';

import { VideoTrack } from './VideoTrack';

// LiveKit 이 내부적으로 갱신하는 audioLevel 을 일정 주기로 읽어 발화 여부를 판단한다.
function useSpeakingThreshold(
  participant: LocalParticipant | RemoteParticipant,
  threshold: number = 0.05,
) {
  const [isLoud, setIsLoud] = useState(false);

  useEffect(() => {
    const interval = setInterval(() => {
      setIsLoud(participant.isSpeaking && participant.audioLevel > threshold);
    }, 150);
    return () => clearInterval(interval);
  }, [participant, threshold]);

  return isLoud;
}

// 개별 참가자 카드 (비디오 또는 아바타 + 이름 + 마이크 상태)
export function ParticipantCard({
  participant,
  count,
  forceCameraOnly,
}: {
  participant: LocalParticipant | RemoteParticipant;
  count: number;
  forceCameraOnly?: boolean;
}) {
  const isMicOn = participant.isMicrophoneEnabled;

  const cameraPublication = Array.from(participant.getTrackPublications().values()).find(
    (pub) => pub.source === Track.Source.Camera && pub.track,
  );

  const screenPublication = Array.from(participant.getTrackPublications().values()).find(
    (pub) => pub.source === Track.Source.ScreenShare && pub.track,
  );

  const displayPub = (forceCameraOnly ? undefined : screenPublication) ?? cameraPublication;
  const hasCam = !!displayPub?.track;

  // identity 는 memberId 라 그대로 보여주면 숫자가 뜬다 — 접속자 조회로 이름·사진을 채운다.
  // 아직 응답이 오지 않았거나 방금 들어와 목록에 없으면 identity 로 버틴다.
  // 카드마다 호출해도 쿼리 키가 같아 요청은 1건으로 합쳐진다.
  const { meetingId } = useParams<{ meetingId: string }>();
  const { data: connected } = useConnectedMembers(meetingId);
  const connectedMember = connected?.connectedMembers.find(
    (member) => String(member.memberId) === participant.identity,
  );

  // 접속자를 찾았으면 프로필이 비어 있어도(탈퇴 등 name·email null) 코드베이스 공통 폴백을 따른다.
  // 목록에 아직 없으면(방금 입장) identity 라도 보여줘야 사람이 구분된다.
  const displayName = connectedMember
    ? connectedMember.name || connectedMember.email || '이름 없음'
    : (participant.identity ?? '알 수 없음');
  const profileUrl = connectedMember?.profileUrl;
  const initial = (displayName[0] ?? '?').toUpperCase();

  // 폰트 크기: 인원 많을수록 작게
  const avatarSize =
    count <= 2 ? 'text-6xl h-24 w-24' : count <= 4 ? 'text-4xl h-16 w-16' : 'text-2xl h-12 w-12';

  const isLoud = useSpeakingThreshold(participant, 0.05);

  return (
    <div
      className="flex h-full min-h-0 w-full min-w-0 items-center justify-center p-1"
      style={{ containerType: 'size' }}
    >
      {/*
        카드는 트랙 비율과 무관하게 항상 16:9 — 컨테이너 안에 들어가는 최대 16:9 사각형이다.
        영상은 object-cover 로 이 박스를 꽉 채우므로(넘치는 쪽은 잘림) 타일 배경이
        영상 뒤로 비쳐 검은 자투리가 남는 일이 없다.
        발화 표시는 ring 대신 outline + offset — offset 은 색을 칠하지 않아
        카드와 테두리 사이가 배경으로 비면서 떨어져 보인다 (Discord 방식).
      */}
      <div
        className={`bg-stage-tile shadow-card relative flex items-center justify-center overflow-hidden rounded-xl transition-all duration-200 ${isLoud ? 'outline-success outline-2 outline-offset-2' : ''}`}
        style={{
          width: '100cqw',
          height: '100cqh',
          maxWidth: 'calc(100cqh * 16 / 9)', // 가로 최대치 (16:9)
          maxHeight: 'calc(100cqw * 9 / 16)', // 세로 최대치 (16:9)
        }}
      >
        {/* 비디오 → 프로필 사진 → 이름 첫 글자 순으로 채운다 */}
        {hasCam && displayPub ? (
          // 내 카메라만 거울 모드 — 화면 공유(글자가 뒤집힌다)와 상대 영상은 그대로 둔다
          <VideoTrack
            publication={displayPub}
            mirror={participant.isLocal && displayPub.source === Track.Source.Camera}
          />
        ) : profileUrl ? (
          // 구글 프로필처럼 외부 호스트라 next/image 대신 img 를 쓴다 (도메인 설정 없이 동작)
          // eslint-disable-next-line @next/next/no-img-element
          <img
            src={profileUrl}
            alt={displayName}
            className={`rounded-full object-cover ${avatarSize}`}
          />
        ) : (
          <div
            className={`bg-stage-tile-empty text-stage-on-dark flex items-center justify-center rounded-full font-bold ${avatarSize}`}
          >
            {initial}
          </div>
        )}

        {/* 하단 이름 + 마이크 상태 */}
        <div className="from-stage-overlay absolute inset-x-0 bottom-0 flex items-center justify-between bg-gradient-to-t px-3 py-2">
          <span className="text-stage-on-dark truncate text-xs font-medium">{displayName}</span>
          {!isMicOn && <MicOff size={12} className="text-error shrink-0" />}
        </div>
      </div>
    </div>
  );
}
