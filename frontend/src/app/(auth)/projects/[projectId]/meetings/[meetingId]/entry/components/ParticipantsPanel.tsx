'use client';

import { Camera, CameraOff, Mic, MicOff, Users, User } from 'lucide-react';

import { ConnectedParticipant } from '@/hooks/useConnectedMembers';
import { MeetingParticipant } from '@/hooks/useMeetings';

interface ParticipantsPanelProps {
  participants: MeetingParticipant[];
  connectedMembers: ConnectedParticipant[];
}

export function ParticipantsPanel({ participants, connectedMembers }: ParticipantsPanelProps) {
  return (
    <div className="flex flex-col h-full">
      <h2 className="text-text-primary text-sm font-semibold flex items-center gap-2 mb-4">
        <Users size={15} /> 참가자 ({participants.length}명)
      </h2>
      
      <div className="flex-1 flex flex-col gap-2 overflow-y-auto pr-1">
        {participants.length === 0 ? (
          <p className="text-text-muted text-xs">참가자가 없습니다.</p>
        ) : (
          participants.map((p) => {
            const connected = connectedMembers.find((c) => c.memberId === p.memberId);
            const isOnline = !!connected;
            
            return (
              <div
                key={p.memberId}
                className={`flex items-center gap-3 rounded-lg p-3 transition-colors ${
                  // 오프라인 행은 02 — 01 은 흰 바탕에서 3% 차이라 사실상 안 보인다
                  isOnline ? 'bg-success/5 border border-success/10' : 'bg-bg-tertiary'
                }`}
              >
                <div className="relative shrink-0">
                  {p.profileImageUrl ? (
                    <img 
                      src={p.profileImageUrl} 
                      alt={p.name} 
                      className="w-9 h-9 rounded-full object-cover border border-border" 
                    />
                  ) : (
                    <div className="bg-bg-active flex h-9 w-9 items-center justify-center rounded-full text-text-secondary">
                      <User size={16} />
                    </div>
                  )}
                  {isOnline && (
                    <span className="absolute bottom-0 right-0 h-2.5 w-2.5 rounded-full border-2 border-bg-primary bg-success"></span>
                  )}
                </div>
                <div className="min-w-0 flex-1">
                  <div className="flex items-center gap-2">
                    <p className="text-text-primary truncate text-sm font-medium">
                      {p.name}
                    </p>
                    {p.role === 'HOST' && <span title="주최자" className="text-xs">👑</span>}
                  </div>
                  {isOnline ? (
                    <div className="mt-1 flex gap-2">
                      {connected.micEnabled ? (
                        <Mic size={12} className="text-success" />
                      ) : (
                        <MicOff size={12} className="text-error" />
                      )}
                      {connected.camEnabled ? (
                        <Camera size={12} className="text-success" />
                      ) : (
                        <CameraOff size={12} className="text-text-muted" />
                      )}
                    </div>
                  ) : (
                    <p className="text-text-muted text-xs mt-0.5">오프라인</p>
                  )}
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
