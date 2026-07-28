'use client';

import {
  LocalParticipant,
  RemoteParticipant,
  Track,
  TrackPublication,
} from 'livekit-client';
import {
  Camera,
  CameraOff,
  Mic,
  MicOff,
  Monitor,
  MonitorOff,
  PhoneOff,
  PhoneForwarded,
} from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import { useEffect, useMemo, useRef, useState } from 'react';

import { Button, Dialog, dialog } from '@/components/common';
import { useLiveKitRoom } from '@/hooks/useLiveKitRoom';
import { useMeetings } from '@/hooks/useMeetings';
import { useMeetingSettingsStore } from '@/store/useMeetingSettingsStore';

// ── 인원 수별 그리드 클래스 (최대 10명) ──────────────────────────
function getGridClass(count: number): string {
  if (count <= 1) return 'grid-cols-1 grid-rows-1';
  if (count === 2) return 'grid-cols-2 grid-rows-1';
  if (count <= 4) return 'grid-cols-2 grid-rows-2';
  if (count <= 6) return 'grid-cols-3 grid-rows-2';
  if (count <= 9) return 'grid-cols-3 grid-rows-3';
  return 'grid-cols-5 grid-rows-2'; // 10명
}

// ── 비디오 트랙을 video 엘리먼트에 바인딩하는 컴포넌트 ────────────
function VideoTrack({ publication }: { publication: TrackPublication }) {
  const ref = useRef<HTMLVideoElement>(null);

  useEffect(() => {
    const track = publication.track;
    const el = ref.current;
    if (!track || !el) return;
    track.attach(el);
    return () => {
      track.detach(el);
    };
  }, [publication.track]);

  return <video ref={ref} autoPlay muted playsInline className="h-full w-full object-cover" />;
}

// ── 소리 임계값(Threshold) 커스텀 훅 ───────────────────────────
function useSpeakingThreshold(participant: LocalParticipant | RemoteParticipant, threshold: number = 0.05) {
  const [isLoud, setIsLoud] = useState(false);

  useEffect(() => {
    const interval = setInterval(() => {
      // LiveKit 내부적으로 업데이트되는 audioLevel 활용
      if (participant.isSpeaking && participant.audioLevel > threshold) {
        setIsLoud(true);
      } else {
        setIsLoud(false);
      }
    }, 150);
    return () => clearInterval(interval);
  }, [participant, threshold]);

  return isLoud;
}

// ── 개별 참가자 카드 ────────────────────────────────────────────
function ParticipantCard({
  participant,
  count,
  forceCameraOnly,
}: {
  participant: LocalParticipant | RemoteParticipant;
  count: number;
  forceCameraOnly?: boolean;
}) {
  const isMicOn = participant.isMicrophoneEnabled;

  // 카메라 트랙 찾기
  const cameraPublication = Array.from(participant.getTrackPublications().values()).find(
    (pub) => pub.source === Track.Source.Camera && pub.track,
  );

  // 화면 공유 트랙 찾기
  const screenPublication = Array.from(participant.getTrackPublications().values()).find(
    (pub) => pub.source === Track.Source.ScreenShare && pub.track,
  );

  const displayPub = (forceCameraOnly ? undefined : screenPublication) ?? cameraPublication;
  const hasCam = !!displayPub?.track;

  const initial = (participant.identity?.[0] ?? '?').toUpperCase();

  // 폰트 크기: 인원 많을수록 작게
  const avatarSize =
    count <= 2 ? 'text-6xl h-24 w-24' : count <= 4 ? 'text-4xl h-16 w-16' : 'text-2xl h-12 w-12';

  const isLoud = useSpeakingThreshold(participant, 0.05);

  return (
    <div className="flex h-full w-full items-center justify-center p-1 min-h-0 min-w-0" style={{ containerType: 'size' }}>
      <div 
        className={`relative flex items-center justify-center overflow-hidden rounded-xl bg-[#1e1e1e] transition-all duration-200 ${isLoud ? 'ring-2 ring-green-500' : ''}`}
        style={{
          width: '100cqw',
          height: '100cqh',
          maxWidth: 'calc(100cqh * 16 / 9)', // 가로 최대치 (16:9)
          maxHeight: 'calc(100cqw * 9 / 16)' // 세로 최대치 (16:9)
        }}
      >
        {/* 비디오 or 아바타 */}
        {hasCam && displayPub ? (
          <VideoTrack publication={displayPub} />
        ) : (
          <div
            className={`flex items-center justify-center rounded-full bg-[#3a3a3a] font-bold text-white ${avatarSize}`}
          >
            {initial}
          </div>
        )}

        {/* 하단 이름 + 마이크 상태 */}
        <div className="absolute inset-x-0 bottom-0 flex items-center justify-between bg-gradient-to-t from-black/70 px-3 py-2">
          <span className="truncate text-xs font-medium text-white/90">
            {participant.identity ?? '알 수 없음'}
          </span>
          {!isMicOn && <MicOff size={12} className="shrink-0 text-red-400" />}
        </div>
      </div>
    </div>
  );
}

// ── 메인 회의 방 페이지 ─────────────────────────────────────────
export default function MeetingRoomPage() {
  const router = useRouter();
  const { projectId, meetingId } = useParams<{ projectId: string; meetingId: string }>();

  const { isMicOn: initialMic, isCamOn: initialCam } = useMeetingSettingsStore();

  // 회의 제목은 회의 목록 캐시에서 가져온다 (사이드바·entry 페이지와 동일 쿼리)
  const { data: meetings = [] } = useMeetings(projectId);
  const meetingTitle = useMemo(
    () => meetings.find((m) => String(m.id) === meetingId)?.title,
    [meetings, meetingId],
  );

  const {
    connected,
    participants,
    isMicOn,
    isCamOn,
    isScreenSharing,
    toggleMic,
    toggleCamera,
    toggleScreenShare,
    leave,
    endMeeting,
    error,
    role,
  } = useLiveKitRoom(meetingId, {
    initialMic,
    initialCam,
    onDisconnected: () => {
      // 호스트가 종료하거나 강제 종료 시 Entry 페이지로 이동
      router.replace(`/projects/${projectId}/meetings/${meetingId}/entry`);
    },
  });

  const isHost = role === 'HOST';

  const handleLeave = () => {
    leave();
    router.replace(`/projects/${projectId}/meetings/${meetingId}/entry`);
  };

  const handleEndMeeting = async () => {
    try {
      await endMeeting();
      router.replace(`/projects/${projectId}/dashboard`);
    } catch {
      // 오류 시에도 dashboard로 이동
      router.replace(`/projects/${projectId}/dashboard`);
    }
  };

  const handleConfirmEndMeeting = () => {
    dialog.open(
      <Dialog>
        <Dialog.Header>회의 종료</Dialog.Header>
        <Dialog.Body>
          정말 회의를 종료하시겠습니까? 참여 중인 모든 인원이 퇴장됩니다.
        </Dialog.Body>
        <Dialog.Footer>
          <Button variant="outline" onClick={() => dialog.close()}>
            취소
          </Button>
          <Button
            variant="danger"
            onClick={() => {
              dialog.close();
              handleEndMeeting();
            }}
          >
            종료하기
          </Button>
        </Dialog.Footer>
      </Dialog>,
    );
  };

  const count = participants.length;
  const gridClass = getGridClass(count);

  // 활성화된 화면 공유 찾기
  let screenSharePub: TrackPublication | undefined;
  let screenShareParticipant: LocalParticipant | RemoteParticipant | undefined;
  for (const p of participants) {
    const pub = Array.from(p.getTrackPublications().values()).find(
      (t) => t.source === Track.Source.ScreenShare && t.track,
    );
    if (pub) {
      screenSharePub = pub;
      screenShareParticipant = p;
      break;
    }
  }

  if (error) {
    return (
      <div className="flex min-h-full items-center justify-center bg-[#111]">
        <div className="text-center">
          <p className="mb-4 text-red-400">{error}</p>
          <button
            onClick={() => router.back()}
            className="rounded-lg bg-white/10 px-4 py-2 text-sm text-white hover:bg-white/20"
          >
            돌아가기
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="absolute inset-0 flex flex-col bg-[#111] overflow-hidden">
      {/* 상단 헤더 섹션 (물리적 분리) */}
      <div className="flex h-16 shrink-0 items-center justify-between bg-[#1a1a1a] px-6 border-b border-white/10 z-20">
        {/* 왼쪽: 회의 제목 */}
        {/* TODO: 세션 진행 상태(현재 세션 주제·남은 시간·다음 세션 전환)는
            서버가 현재 세션을 내려주는 API가 생기면 여기에 붙인다. */}
        <span className="text-sm font-semibold text-white">{meetingTitle ?? '회의'}</span>

        {/* 오른쪽: 회의 종료 버튼 */}
        <div className="flex items-center gap-3">
          {isHost && (
            <button
              onClick={handleConfirmEndMeeting}
              className="flex items-center gap-1.5 rounded-lg bg-red-600 px-3 py-1.5 text-sm font-medium text-white transition-colors hover:bg-red-700"
            >
              <PhoneForwarded size={14} />
              회의 종료
            </button>
          )}
        </div>
      </div>

      {/* 메인 회의 섹션 */}
      <div className="relative flex-1 flex flex-col min-h-0 overflow-hidden">
        {/* 좌측 하단 연결 상태 오버레이 */}
        <div className="absolute bottom-6 left-6 z-20 flex items-center gap-2 bg-black/40 backdrop-blur-sm px-3 py-1.5 rounded-full pointer-events-none">
          <span
            className={`h-2 w-2 rounded-full ${connected ? 'bg-green-400' : 'bg-yellow-400'}`}
          />
          <span className="text-sm text-white/80">{connected ? '연결됨' : '연결 중...'}</span>
        </div>

      {/* 중앙 하단 플로팅 컨트롤 바 (호버 영역) */}
      <div className="absolute bottom-0 inset-x-0 h-32 z-20 flex items-end justify-center pb-6 opacity-0 hover:opacity-100 transition-opacity duration-300">
        <div className="flex items-center gap-3 bg-[#1a1a1a]/80 backdrop-blur-md px-6 py-3 rounded-full border border-white/10 pointer-events-auto shadow-lg">
          {/* 마이크 */}
          <button
            onClick={toggleMic}
            title={isMicOn ? '마이크 끄기' : '마이크 켜기'}
            className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
              isMicOn ? 'bg-white/15 hover:bg-white/25' : 'bg-red-500 hover:bg-red-600'
            }`}
          >
            {isMicOn ? (
              <Mic size={20} className="text-white" />
            ) : (
              <MicOff size={20} className="text-white" />
            )}
          </button>

          {/* 카메라 */}
          <button
            onClick={toggleCamera}
            title={isCamOn ? '카메라 끄기' : '카메라 켜기'}
            className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
              isCamOn ? 'bg-white/15 hover:bg-white/25' : 'bg-white/10 hover:bg-white/20'
            }`}
          >
            {isCamOn ? (
              <Camera size={20} className="text-white" />
            ) : (
              <CameraOff size={20} className="text-white/50" />
            )}
          </button>

          {/* 화면 공유 (호스트 전용) */}
          {isHost && (
            <button
              onClick={toggleScreenShare}
              title={isScreenSharing ? '화면 공유 중지' : '화면 공유'}
              className={`flex h-12 w-12 items-center justify-center rounded-full transition-colors ${
                isScreenSharing ? 'bg-green-500 hover:bg-green-600' : 'bg-white/10 hover:bg-white/20'
              }`}
            >
              {isScreenSharing ? (
                <Monitor size={20} className="text-white" />
              ) : (
                <MonitorOff size={20} className="text-white/50" />
              )}
            </button>
          )}

          {/* 나가기 */}
          <button
            onClick={handleLeave}
            title="나가기"
            className="flex h-12 w-12 items-center justify-center rounded-full bg-red-500 transition-colors hover:bg-red-600"
          >
            <PhoneOff size={20} className="text-white" />
          </button>
        </div>
      </div>

      {/* 메인 영역 (화면 공유 유무에 따라 분기) */}
      {screenSharePub ? (
        <div className="flex flex-1 flex-col lg:flex-row gap-2 p-3 overflow-hidden min-h-0 relative z-10">
          {/* 큰 화면 (공유 화면) */}
          <div className="flex-1 overflow-hidden relative flex items-center justify-center min-h-0" style={{ containerType: 'size' }}>
            <div 
              className="relative overflow-hidden bg-black rounded-xl flex items-center justify-center"
              style={{
                width: '100cqw',
                height: '100cqh',
                maxWidth: 'calc(100cqh * 16 / 9)',
                maxHeight: 'calc(100cqw * 9 / 16)'
              }}
            >
              <VideoTrack publication={screenSharePub} />
              <div className="absolute top-4 left-4 bg-black/60 px-2.5 py-1 rounded-md text-white text-xs font-medium z-10">
                {screenShareParticipant?.identity}님의 화면 공유
              </div>
            </div>
          </div>
          {/* 나머지 참가자 목록 (우측 또는 하단) */}
          <div className="flex lg:flex-col gap-2 overflow-x-auto lg:overflow-y-auto lg:w-64 shrink-0 custom-scrollbar p-1">
            {participants.map((p) => (
              <div key={p.identity} className="w-40 h-[90px] lg:w-full lg:h-auto lg:aspect-video shrink-0 relative rounded-xl overflow-hidden">
                <div className="absolute inset-0">
                  <ParticipantCard participant={p} count={count} forceCameraOnly />
                </div>
              </div>
            ))}
          </div>
        </div>
      ) : (
        <div className={`grid flex-1 gap-2 p-3 min-h-0 overflow-hidden relative z-10 ${gridClass} place-items-center`}>
          {participants.map((p) => (
            <ParticipantCard key={p.identity} participant={p} count={count} />
          ))}
          {participants.length === 0 && (
            <div className="flex items-center justify-center col-span-full h-full">
              <p className="text-sm text-white/30">참가자를 기다리는 중...</p>
            </div>
          )}
        </div>
      )}
      </div>
    </div>
  );
}
