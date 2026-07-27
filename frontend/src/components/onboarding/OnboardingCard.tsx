'use client';

import { useState } from 'react';

import { Button, toast } from '@/components/common';

import CreateProjectForm from './CreateProjectForm';

type Mode = 'choice' | 'create' | 'join';

export default function OnboardingCard() {
  const [mode, setMode] = useState<Mode>('choice');

  return (
    <div className="mx-auto grid min-h-[460px] w-full max-w-md items-center rounded-md bg-bg-primary text-center shadow-card p-6 sm:p-8">
      {/* Choice Flow */}
      <div
        style={{ gridArea: '1 / 1' }}
        className={`w-full transition-all duration-300 ${
          mode === 'choice'
            ? 'visible translate-y-0 opacity-100 delay-150'
            : 'invisible translate-y-4 opacity-0'
        }`}
      >
        <h1 className="mb-2 text-2xl font-bold text-text-primary">Join or Create a Project</h1>
        <p className="mb-8 text-sm text-text-secondary">
          Start collaborating by joining an existing project or setting up a new one
        </p>

        <div className="mx-auto flex w-full max-w-sm flex-col gap-4">
          <Button
            onClick={() => toast.info('준비 중인 기능입니다.')}
            className="w-full py-3 text-sm font-medium"
          >
            Join a Project
          </Button>
          <Button
            variant="secondary"
            onClick={() => setMode('create')}
            className="w-full py-3 text-sm font-medium bg-btn-secondary text-white border-none hover:bg-btn-secondary/90"
          >
            Create a New Project
          </Button>
        </div>
      </div>

      {/* Create Flow */}
      <div
        style={{ gridArea: '1 / 1' }}
        className={`w-full transition-all duration-300 ${
          mode === 'create'
            ? 'visible translate-y-0 opacity-100 delay-150'
            : 'invisible translate-y-4 opacity-0'
        }`}
      >
        <CreateProjectForm onBack={() => setMode('choice')} />
      </div>
    </div>
  );
}
