'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';

interface CreateProjectFormProps {
  onBack?: () => void;
}

export default function CreateProjectForm({ onBack }: CreateProjectFormProps) {
  const [step, setStep] = useState(0);
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [target, setTarget] = useState('');
  const [goal, setGoal] = useState('');
  const [loading, setLoading] = useState(false);
  const router = useRouter();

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

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);

    try {
      const token = document.cookie.split('accessToken=')[1]?.split(';')[0];
      
      const answers = [];
      if (goal) answers.push({ questionKey: 'goal', answerText: goal });
      if (target) answers.push({ questionKey: 'target', answerText: target });

      const res = await fetch('/api/projects', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'Authorization': `Bearer ${token}`
        },
        body: JSON.stringify({
          projectName: name,
          description: description || undefined,
          interviewAnswers: answers
        })
      });

      if (res.ok) {
        try {
          const checkRes = await fetch('/api/projects/me', {
            headers: { Authorization: `Bearer ${token}` }
          });
          if (checkRes.ok) {
            const projects = await checkRes.json();
            if (Array.isArray(projects) && projects.length > 0) {
              router.push(`/projects/${projects[0].projectId}/dashboard`);
              return;
            }
          }
        } catch (err) {
          console.error('Failed to fetch projects after creation:', err);
        }
        router.push('/dashboard');
      } else {
        alert('프로젝트 생성에 실패했습니다.');
        setLoading(false);
      }
    } catch (err) {
      alert('오류가 발생했습니다.');
      setLoading(false);
    }
  };

  const getStepClass = (stepIndex: number) => {
    if (step === stepIndex) return 'visible translate-x-0 opacity-100 delay-150';
    if (step > stepIndex) return 'invisible -translate-x-4 opacity-0';
    return 'invisible translate-x-4 opacity-0';
  };

  return (
    <div className="flex w-full flex-col text-left">
      <h1 className="mb-2 text-2xl font-bold text-text-primary text-center">Create a Project</h1>
      <p className="mb-6 text-sm text-text-secondary text-center">Please enter basic information to create a new team project.</p>
      
      <div className="mb-8 flex items-center justify-center gap-1 sm:gap-2">
        {[0, 1, 2, 3, 4].map((stepIndex) => {
          const stepNumber = stepIndex + 1;
          return (
          <div key={stepNumber} className="flex items-center gap-1 sm:gap-2">
            <div
              className={`flex h-6 w-6 sm:h-8 sm:w-8 items-center justify-center rounded-full text-xs sm:text-sm font-semibold transition-colors ${
                step === stepIndex
                  ? 'bg-text-primary text-white'
                  : step > stepIndex
                  ? 'bg-text-primary/20 text-text-primary'
                  : 'bg-bg-secondary text-text-muted'
              }`}
            >
              {stepNumber}
            </div>
            {stepNumber < 5 && <div className="h-px w-2 bg-border sm:w-4" />}
          </div>
        )})}
      </div>

      <form onSubmit={step === 4 ? handleSubmit : handleNext} className="mx-auto flex w-full max-w-md flex-col gap-4">
        <div className="mx-auto grid min-h-[140px] w-full items-start">
          <div style={{ gridArea: '1 / 1' }} className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(0)}`}>
            <label htmlFor="projectName" className="text-sm font-medium text-text-primary">
              Project Name <span className="text-error">*</span>
            </label>
            <input
              id="projectName"
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Enter project name"
              className="rounded-sm border border-border bg-bg-primary px-3 py-2 text-sm text-text-primary placeholder:text-text-muted focus:border-text-primary focus:outline-none focus:ring-1 focus:ring-text-primary"
              required
              disabled={loading}
            />
          </div>

          <div style={{ gridArea: '1 / 1' }} className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(1)}`}>
            <label htmlFor="description" className="text-sm font-medium text-text-primary">
              Project Description <span className="font-normal text-text-muted">(Optional)</span>
            </label>
            <textarea
              id="description"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Enter description"
              className="min-h-[80px] rounded-sm border border-border bg-bg-primary px-3 py-2 text-sm text-text-primary placeholder:text-text-muted focus:border-text-primary focus:outline-none focus:ring-1 focus:ring-text-primary"
              disabled={loading}
            />
          </div>

          <div style={{ gridArea: '1 / 1' }} className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(2)}`}>
            <label htmlFor="target" className="text-sm font-medium text-text-primary">
              Project Target <span className="font-normal text-text-muted">(Optional)</span>
            </label>
            <input
              id="target"
              type="text"
              value={target}
              onChange={(e) => setTarget(e.target.value)}
              placeholder="e.g. 사내 협업 팀"
              className="rounded-sm border border-border bg-bg-primary px-3 py-2 text-sm text-text-primary placeholder:text-text-muted focus:border-text-primary focus:outline-none focus:ring-1 focus:ring-text-primary"
              disabled={loading}
            />
          </div>

          <div style={{ gridArea: '1 / 1' }} className={`flex w-full flex-col gap-1.5 transition-all duration-300 ${getStepClass(3)}`}>
            <label htmlFor="goal" className="text-sm font-medium text-text-primary">
              Project Goal <span className="font-normal text-text-muted">(Optional)</span>
            </label>
            <input
              id="goal"
              type="text"
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              placeholder="e.g. AI 기반 회의 자동 문서화"
              className="rounded-sm border border-border bg-bg-primary px-3 py-2 text-sm text-text-primary placeholder:text-text-muted focus:border-text-primary focus:outline-none focus:ring-1 focus:ring-text-primary"
              disabled={loading}
            />
          </div>

          <div style={{ gridArea: '1 / 1' }} className={`flex w-full flex-col gap-2 rounded-sm border border-border bg-bg-secondary p-3 transition-all duration-300 ${getStepClass(4)}`}>
            <h3 className="text-sm font-semibold text-text-primary">Project Summary</h3>
            <div className="flex flex-col gap-1 text-sm">
              <p><span className="text-text-secondary">Name:</span> {name}</p>
              {description && <p><span className="text-text-secondary">Desc:</span> {description}</p>}
              {target && <p><span className="text-text-secondary">Target:</span> {target}</p>}
              {goal && <p><span className="text-text-secondary">Goal:</span> {goal}</p>}
            </div>
            <p className="mt-2 text-xs text-text-secondary">이 정보로 프로젝트를 생성하시겠습니까?</p>
          </div>
        </div>
        
        <div className="mt-2 flex w-full gap-2">
          <button
            type="button"
            onClick={handlePrev}
            disabled={loading}
            className="w-1/3 rounded-sm border border-border bg-bg-primary px-4 py-2 text-sm font-medium text-text-primary transition-colors hover:bg-bg-hover focus:outline-none focus:ring-2 focus:ring-border disabled:opacity-50"
          >
            Back
          </button>
          <button
            type="submit"
            disabled={loading}
            className="w-2/3 rounded-sm bg-btn-secondary px-4 py-2 text-sm font-medium text-text-btn transition-colors hover:bg-btn-secondary/90 focus:outline-none focus:ring-2 focus:ring-btn-secondary focus:ring-offset-2 disabled:opacity-50"
          >
            {step === 4 ? (loading ? 'Creating...' : 'Create Project') : 'Next'}
          </button>
        </div>
      </form>
    </div>
  );
}
