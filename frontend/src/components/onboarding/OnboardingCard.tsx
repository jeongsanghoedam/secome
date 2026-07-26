'use client';

import { useState } from 'react';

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
          <button
            onClick={() => alert('No content yet')}
            className="w-full rounded-sm bg-btn-primary px-4 py-3 text-sm font-medium text-text-btn transition-colors hover:bg-btn-primary/90 focus:outline-none focus:ring-2 focus:ring-btn-primary"
          >
            Join a Project
          </button>
          <button
            onClick={() => setMode('create')}
            className="w-full rounded-sm bg-btn-secondary px-4 py-3 text-sm font-medium text-text-btn transition-colors hover:bg-btn-secondary/90 focus:outline-none focus:ring-2 focus:ring-btn-secondary"
          >
            Create a New Project
          </button>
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
