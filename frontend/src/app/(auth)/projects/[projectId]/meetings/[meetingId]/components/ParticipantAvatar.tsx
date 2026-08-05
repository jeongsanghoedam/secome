'use client';

import { LocalParticipant, RemoteParticipant } from 'livekit-client';
import { Mic, MicOff } from 'lucide-react';

import { useParticipantProfile, useSpeakingThreshold } from '@/hooks/useParticipantDisplay';

/**
 * 참가자 프로필 하나 — 영상 없이 사진(또는 이름 첫 글자)만.
 * 공유 화면이 좁아져 참가자 영상을 접었을 때 "누가 있는지"만 남긴다.
 *
 * <p>영상이 사라져도 <b>마이크 상태와 발화 여부는 유지한다</b> — 지금 누가 말하는지,
 * 누가 음소거인지는 화면 공유 중에 오히려 더 필요한 정보다. 상태는 셋으로 구분된다:
 * 음소거(빨간 MicOff) · 말하는 중(초록 Mic + 초록 테두리) · 켜져 있고 조용함(회색 Mic).
 */
export function ParticipantAvatar({
  participant,
}: {
  participant: LocalParticipant | RemoteParticipant;
}) {
  const { displayName, profileUrl, initial } = useParticipantProfile(participant);
  const isLoud = useSpeakingThreshold(participant);
  const isMicOn = participant.isMicrophoneEnabled;

  return (
    <div className="relative shrink-0" title={displayName}>
      {profileUrl ? (
        // 구글 프로필처럼 외부 호스트라 next/image 대신 img 를 쓴다 (도메인 설정 없이 동작)
        // eslint-disable-next-line @next/next/no-img-element
        <img
          src={profileUrl}
          alt={displayName}
          className={`h-11 w-11 rounded-full object-cover transition-all duration-200 ${
            isLoud ? 'outline-success outline-2 outline-offset-2' : ''
          }`}
        />
      ) : (
        <div
          className={`bg-stage-tile-empty text-stage-on-dark flex h-11 w-11 items-center justify-center rounded-full text-base font-bold transition-all duration-200 ${
            isLoud ? 'outline-success outline-2 outline-offset-2' : ''
          }`}
        >
          {initial}
        </div>
      )}

      <span
        className="bg-stage-tile absolute -right-0.5 -bottom-0.5 flex h-5 w-5 items-center justify-center rounded-full"
        aria-label={isMicOn ? (isLoud ? '말하는 중' : '마이크 켜짐') : '음소거'}
      >
        {isMicOn ? (
          <Mic size={11} className={isLoud ? 'text-success' : 'text-stage-on-dark-muted'} />
        ) : (
          <MicOff size={11} className="text-error" />
        )}
      </span>
    </div>
  );
}
