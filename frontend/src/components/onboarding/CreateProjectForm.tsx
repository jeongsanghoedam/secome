'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, toast } from '@/components/common';
import { CHATROOMS_QUERY_KEY } from '@/hooks/useChatRooms';
import { PROJECTS_QUERY_KEY } from '@/hooks/useProjects';
import { api } from '@/lib/api';

interface CreateProjectFormProps {
  onBack?: () => void;
  onSuccess?: (projectId?: number) => void;
}

export default function CreateProjectForm({ onBack, onSuccess }: CreateProjectFormProps) {
  const [step, setStep] = useState(0);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [target, setTarget] = useState('');
  const [goal, setGoal] = useState('');
  const router = useRouter();
  const queryClient = useQueryClient();

  const handleNext = (e: React.FormEvent) => {
    e.preventDefault();
    if (step === 0 && !name.trim()) return;
    setStep(step + 1);
  };

  const handlePrev = () => {
    if (step === 0) {
      onBack?.();
    } else {
      setStep(step - 1);
    }
  };

  const { mutate: createProject, isPending: isCreating } = useMutation({
    mutationFn: (data: { projectName: string; description?: string; interviewAnswers: any[] }) =>
      api.post('/api/projects', data),
    onSuccess: async (createdProject: any) => {
      toast.success('프로젝트를 만들었어요.');
      await queryClient.invalidateQueries({ queryKey: PROJECTS_QUERY_KEY });
      // 프로젝트에 들어가면 기본 채팅방이 함께 생긴다 — 목록의 60초 폴링을 기다리지 않는다
      queryClient.invalidateQueries({ queryKey: CHATROOMS_QUERY_KEY });

      if (onSuccess) {
        onSuccess(createdProject?.projectId);
        return;
      }

      if (createdProject?.projectId) {
        // ?setup=1 — 대시보드가 이 플래그를 보고 초기 문서 생성 다이얼로그를 1회 띄운다
        router.push(`/projects/${createdProject.projectId}/dashboard?setup=1`);
        return;
      }

      try {
        const projects = await api.get<any[]>('/api/projects/me');
        if (Array.isArray(projects) && projects.length > 0) {
          router.push(`/projects/${projects[0].projectId}/dashboard?setup=1`);
          return;
        }
      } catch (err) {
        console.error('Failed to fetch projects after creation:', err);
      }
      router.push('/dashboard');
    },
    onError: () => {
      toast.error('프로젝트 생성에 실패했습니다.');
    },
  });

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();

    // 건너뛴 질문도 answerText: null 로 실어 보낸다 — 그래야 [인터뷰 추천 질문] 이
    // 이미 노출된 질문을 다시 추천하지 않는다.
    createProject({
      projectName: name,
      description: description || undefined,
      interviewAnswers: [
        { questionText: '프로젝트의 목표는 무엇인가요?', answerText: goal.trim() || null },
        { questionText: '프로젝트의 타겟은 누구인가요?', answerText: target.trim() || null },
      ],
    });
  };

  const getStepClass = (stepIndex: number) => {
    if (step === stepIndex) return 'visible translate-x-0 opacity-100 delay-150';
    if (step > stepIndex) return 'invisible -translate-x-4 opacity-0';
    return 'invisible translate-x-4 opacity-0';
  };

  return (
    <div className="flex w-full flex-col text-left">
      <h1 className="text-text-primary mb-2 text-center text-2xl font-bold">프로젝트 생성하기</h1>
      <p className="text-text-secondary mb-6 text-center text-sm">
        새 팀 프로젝트를 생성하기 위해 기본 정보를 입력해주세요.
      </p>

      <div className="mb-8 flex items-center justify-center gap-1 sm:gap-2">
        {[0, 1, 2, 3, 4].map((stepIndex) => {
          const stepNumber = stepIndex + 1;
          return (
            <div key={stepNumber} className="flex items-center gap-1 sm:gap-2">
              <div
                className={`flex h-6 w-6 items-center justify-center rounded-full text-xs font-semibold transition-colors sm:h-8 sm:w-8 sm:text-sm ${
                  step === stepIndex
                    ? 'bg-btn-primary text-btn-primary-text'
                    : step > stepIndex
                      ? 'bg-text-primary/20 text-text-primary'
                      : 'bg-bg-secondary text-text-muted'
                }`}
              >
                {stepNumber}
              </div>
              {stepNumber < 5 && <div className="bg-border h-px w-2 sm:w-4" />}
            </div>
          );
        })}
      </div>

      <form
        onSubmit={step === 4 ? handleSubmit : handleNext}
        className="mx-auto flex w-full max-w-md flex-col gap-4"
      >
        <div className="mx-auto grid min-h-35 w-full items-start">
          <div
            style={{ gridArea: '1 / 1' }}
            className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(0)}`}
          >
            <label htmlFor="projectName" className="text-text-primary text-sm font-medium">
              프로젝트 이름 <span className="text-error">*</span>
            </label>
            <input
              id="projectName"
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="프로젝트 이름을 입력하세요"
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              required
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(1)}`}
          >
            <label htmlFor="description" className="text-text-primary text-sm font-medium">
              프로젝트 설명 <span className="text-text-muted font-normal">(선택)</span>
            </label>
            <textarea
              id="description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="설명을 입력하세요"
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary min-h-20 rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(2)}`}
          >
            <label htmlFor="target" className="text-text-primary text-sm font-medium">
              프로젝트 타겟 <span className="text-text-muted font-normal">(선택)</span>
            </label>
            <input
              id="target"
              type="text"
              value={target}
              onChange={(e) => setTarget(e.target.value)}
              placeholder="예: 사내 협업 팀"
              maxLength={1000}
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(3)}`}
          >
            <label htmlFor="goal" className="text-text-primary text-sm font-medium">
              프로젝트 목표 <span className="text-text-muted font-normal">(선택)</span>
            </label>
            <input
              id="goal"
              type="text"
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              placeholder="예: AI 기반 회의 자동 문서화"
              maxLength={1000}
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`border-border bg-bg-secondary flex w-full flex-col gap-2 rounded-sm border p-3 transition-all duration-300 ${getStepClass(4)}`}
          >
            <h3 className="text-text-primary text-sm font-semibold">프로젝트 요약</h3>
            <div className="flex flex-col gap-1 text-sm">
              <p>
                <span className="text-text-secondary">이름:</span> {name}
              </p>
              {description && (
                <p>
                  <span className="text-text-secondary">설명:</span> {description}
                </p>
              )}
              {target && (
                <p>
                  <span className="text-text-secondary">타겟:</span> {target}
                </p>
              )}
              {goal && (
                <p>
                  <span className="text-text-secondary">목표:</span> {goal}
                </p>
              )}
            </div>
            <p className="text-text-secondary mt-2 text-xs">
              이 정보로 프로젝트를 생성하시겠습니까?
            </p>
          </div>
        </div>

        <div className="mt-2 flex w-full gap-2">
          <Button type="button" variant="secondary" onClick={handlePrev} className="w-1/3">
            뒤로
          </Button>
          <Button type="submit" variant="primary" isLoading={isCreating} className="w-2/3">
            {step === 4 ? (isCreating ? '생성 중...' : '프로젝트 생성') : '다음'}
          </Button>
        </div>
      </form>
    </div>
  );
}
