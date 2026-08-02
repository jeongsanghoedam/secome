'use client';

import { useState } from 'react';

import { Button, toast } from '@/components/common';

import CreateProjectForm from './CreateProjectForm';

type Mode = 'choice' | 'create' | 'join';

export default function OnboardingCard() {
  const [mode, setMode] = useState<Mode>('choice');

  return (
    <div className="bg-bg-primary shadow-card mx-auto grid min-h-115 w-full max-w-md items-center rounded-md p-6 text-center sm:p-8">
      {/* Choice Flow */}
      <div
        style={{ gridArea: '1 / 1' }}
        className={`w-full transition-all duration-300 ${
          mode === 'choice'
            ? 'visible translate-y-0 opacity-100 delay-150'
            : 'invisible translate-y-4 opacity-0'
        }`}
      >
        <h1 className="text-text-primary mb-2 text-2xl font-bold">프로젝트 참가 또는 생성</h1>
        <p className="text-text-secondary mb-8 text-sm">
          기존 프로젝트에 참가하거나 새 프로젝트를 만들어 협업을 시작하세요
        </p>

        <div className="mx-auto flex w-full max-w-sm flex-col gap-4">
          <Button
            onClick={() => toast.info('준비 중인 기능입니다.')}
            className="w-full py-3 text-sm font-medium"
          >
            프로젝트 참가하기
          </Button>
          {/* variant 가 배경·글자색을 책임진다. 예전엔 text-white 덮어쓰기로 연회색 위 흰 글자
              — 사실상 안 보이는 버튼이었다 */}
          <Button
            variant="secondary"
            onClick={() => setMode('create')}
            className="w-full py-3 text-sm font-medium"
          >
            새 프로젝트 생성하기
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
