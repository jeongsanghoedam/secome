'use client';

import { Camera, CameraOff, Mic, MicOff, Users } from 'lucide-react';

import { ConnectedParticipant, useConnectedMembers } from '@/hooks/useConnectedMembers';

function ParticipantAvatar({
  role,
  micEnabled,
  camEnabled,
}: Pick<ConnectedParticipant, 'role' | 'micEnabled' | 'camEnabled'>) {
  return (
    <div className="bg-bg-secondary flex items-center gap-3 rounded-lg p-3">
      <div className="bg-bg-active flex h-9 w-9 shrink-0 items-center justify-center rounded-full">
        <Users size={16} className="text-text-secondary" />
      </div>
      <div className="min-w-0 flex-1">
        <p className="text-text-primary truncate text-sm font-medium">
          {role === 'HOST' ? '호스트' : '참가자'}
        </p>
        <div className="mt-0.5 flex gap-2">
          {micEnabled ? (
            <Mic size={12} className="text-success" />
          ) : (
            <MicOff size={12} className="text-error" />
          )}
          {camEnabled ? (
            <Camera size={12} className="text-success" />
          ) : (
            <CameraOff size={12} className="text-text-muted" />
          )}
        </div>
      </div>
      <span className="text-text-muted bg-bg-active rounded-full px-2 py-0.5 text-[10px]">
        {role === 'HOST' ? 'HOST' : 'MEMBER'}
      </span>
    </div>
  );
}

export function ConnectedMembersPanel({ meetingId }: { meetingId: string }) {
  const { data } = useConnectedMembers(meetingId);
  const participants = data?.connectedMembers ?? [];

  return (
    <div className="bg-bg-primary shadow-card rounded-lg p-4">
      <h2 className="text-text-primary mb-3 flex items-center gap-2 text-sm font-semibold">
        <Users size={15} />
        현재 접속자{' '}
        <span className="text-text-secondary font-normal">({participants.length}명)</span>
      </h2>

      {participants.length === 0 ? (
        <p className="text-text-muted text-xs">아직 아무도 입장하지 않았습니다.</p>
      ) : (
        <div className="flex flex-col gap-2">
          {participants.map((p) => (
            <ParticipantAvatar
              key={p.participantId}
              role={p.role}
              micEnabled={p.micEnabled}
              camEnabled={p.camEnabled}
            />
          ))}
        </div>
      )}
    </div>
  );
}
