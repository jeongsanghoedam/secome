'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useRouter } from 'next/navigation';
import { useState } from 'react';

import { Button, Loader, toast } from '@/components/common';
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
      await queryClient.invalidateQueries({ queryKey: ['projects'] });

      if (onSuccess) {
        onSuccess(createdProject?.projectId);
        return;
      }

      if (createdProject?.projectId) {
        router.push(`/projects/${createdProject.projectId}/dashboard`);
        return;
      }

      try {
        const projects = await api.get<any[]>('/api/projects/me');
        if (Array.isArray(projects) && projects.length > 0) {
          router.push(`/projects/${projects[0].projectId}/dashboard`);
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

    const answers = [];
    if (goal) answers.push({ questionKey: 'goal', answerText: goal });
    if (target) answers.push({ questionKey: 'target', answerText: target });

    createProject({
      projectName: name,
      description: description || undefined,
      interviewAnswers: answers,
    });
  };

  const getStepClass = (stepIndex: number) => {
    if (step === stepIndex) return 'visible translate-x-0 opacity-100 delay-150';
    if (step > stepIndex) return 'invisible -translate-x-4 opacity-0';
    return 'invisible translate-x-4 opacity-0';
  };

  return (
    <div className="flex w-full flex-col text-left">
      <h1 className="text-text-primary mb-2 text-center text-2xl font-bold">Create a Project</h1>
      <p className="text-text-secondary mb-6 text-center text-sm">
        Please enter basic information to create a new team project.
      </p>

      <div className="mb-8 flex items-center justify-center gap-1 sm:gap-2">
        {[0, 1, 2, 3, 4].map((stepIndex) => {
          const stepNumber = stepIndex + 1;
          return (
            <div key={stepNumber} className="flex items-center gap-1 sm:gap-2">
              <div
                className={`flex h-6 w-6 items-center justify-center rounded-full text-xs font-semibold transition-colors sm:h-8 sm:w-8 sm:text-sm ${
                  step === stepIndex
                    ? 'bg-text-primary text-white'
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
              Project Name <span className="text-error">*</span>
            </label>
            <input
              id="projectName"
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Enter project name"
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
              Project Description <span className="text-text-muted font-normal">(Optional)</span>
            </label>
            <textarea
              id="description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Enter description"
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary min-h-20 rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(2)}`}
          >
            <label htmlFor="target" className="text-text-primary text-sm font-medium">
              Project Target <span className="text-text-muted font-normal">(Optional)</span>
            </label>
            <input
              id="target"
              type="text"
              value={target}
              onChange={(e) => setTarget(e.target.value)}
              placeholder="e.g. 사내 협업 팀"
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(3)}`}
          >
            <label htmlFor="goal" className="text-text-primary text-sm font-medium">
              Project Goal <span className="text-text-muted font-normal">(Optional)</span>
            </label>
            <input
              id="goal"
              type="text"
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              placeholder="e.g. AI 기반 회의 자동 문서화"
              className="border-border bg-bg-primary text-text-primary placeholder:text-text-muted focus:border-text-primary focus:ring-text-primary rounded-sm border px-3 py-2 text-sm focus:ring-1 focus:outline-none"
              disabled={isCreating}
            />
          </div>

          <div
            style={{ gridArea: '1 / 1' }}
            className={`border-border bg-bg-secondary flex w-full flex-col gap-2 rounded-sm border p-3 transition-all duration-300 ${getStepClass(4)}`}
          >
            <h3 className="text-text-primary text-sm font-semibold">Project Summary</h3>
            <div className="flex flex-col gap-1 text-sm">
              <p>
                <span className="text-text-secondary">Name:</span> {name}
              </p>
              {description && (
                <p>
                  <span className="text-text-secondary">Desc:</span> {description}
                </p>
              )}
              {target && (
                <p>
                  <span className="text-text-secondary">Target:</span> {target}
                </p>
              )}
              {goal && (
                <p>
                  <span className="text-text-secondary">Goal:</span> {goal}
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
            Back
          </Button>
          <Button type="submit" variant="primary" isLoading={isCreating} className="w-2/3">
            {step === 4 ? (isCreating ? 'Creating...' : 'Create Project') : 'Next'}
          </Button>
        </div>
      </form>
    </div>
  );
}
