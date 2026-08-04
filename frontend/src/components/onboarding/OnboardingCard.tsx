'use client';

import { useState } from 'react';

import { Button } from '@/components/common';

import CreateProjectForm from './CreateProjectForm';
import JoinProjectForm from './JoinProjectForm';

type Mode = 'choice' | 'create' | 'join';

export default function OnboardingCard() {
  const [mode, setMode] = useState<Mode>('choice');

  return (
    <div className="bg-bg-primary shadow-card mx-auto grid min-h-115 w-full max-w-md items-center rounded-md p-6 text-center sm:p-8">
      {/* 활성 흐름 하나만 마운트한다. 예전엔 세 흐름을 같은 그리드 칸에 겹쳐 두고
          투명도로만 숨겼는데, 맨 위에 겹친 참가 폼의 보이지 않는 입력 필드가
          '프로젝트 참가하기' 버튼 클릭을 가로챘다 — opacity-0 은 클릭을 받는다. */}
      {mode === 'choice' && (
        <div className="animate-fade-slide w-full">
          <h1 className="text-text-primary mb-2 text-2xl font-bold">프로젝트 참가 또는 생성</h1>
          <p className="text-text-secondary mb-8 text-sm">
            기존 프로젝트에 참가하거나 새 프로젝트를 만들어 협업을 시작하세요
          </p>

          <div className="mx-auto flex w-full max-w-sm flex-col gap-4">
            <Button onClick={() => setMode('join')} className="w-full py-3 text-sm font-medium">
              프로젝트 참가하기
            </Button>
            <Button
              variant="secondary"
              onClick={() => setMode('create')}
              className="w-full py-3 text-sm font-medium"
            >
              새 프로젝트 생성하기
            </Button>
          </div>
        </div>
      )}

      {mode === 'create' && (
        <div className="animate-fade-slide w-full">
          <CreateProjectForm onBack={() => setMode('choice')} />
        </div>
      )}

      {mode === 'join' && (
        <div className="animate-fade-slide w-full">
          <JoinProjectForm onBack={() => setMode('choice')} />
        </div>
      )}
    </div>
  );
}
