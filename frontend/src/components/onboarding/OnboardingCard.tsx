'use client';

import CreateProjectForm from './CreateProjectForm';
import JoinProjectForm from './JoinProjectForm';

export default function OnboardingCard() {
  return (
    <div className="w-full max-w-3xl rounded-md bg-bg-primary p-6 text-center shadow-card sm:p-8">
      <h1 className="mb-2 text-2xl font-bold text-text-primary">Join or Create a Project</h1>
      <p className="mb-8 text-sm text-text-secondary">
        Start collaborating by joining an existing project or setting up a new one
      </p>

      <div className="flex flex-col sm:flex-row">
        <div className="flex-1">
          <JoinProjectForm />
        </div>
        <div className="my-4 h-px w-full bg-border sm:my-0 sm:block sm:h-auto sm:w-px" />
        <div className="flex-1">
          <CreateProjectForm />
        </div>
      </div>
    </div>
  );
}
