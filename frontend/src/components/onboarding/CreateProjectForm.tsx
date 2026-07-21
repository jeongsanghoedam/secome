'use client';

import { useRouter } from 'next/navigation';
import { useState } from 'react';

export default function CreateProjectForm() {
  const [name, setName] = useState('');
  const [loading, setLoading] = useState(false);
  const router = useRouter();

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;

    setLoading(true);
    // Mock API call
    setTimeout(() => {
      setLoading(false);
      router.push('/dashboard');
    }, 1000);
  };

  return (
    <div className="flex w-full flex-col p-4 sm:p-6 text-left">
      <h2 className="mb-2 text-lg font-semibold text-text-primary">Create a New Project</h2>
      <p className="mb-6 text-sm text-text-secondary">Start a fresh project and invite your collaborators</p>
      <form onSubmit={handleSubmit} className="flex flex-col gap-4">
        <div className="flex flex-col gap-1.5">
          <label htmlFor="projectName" className="text-sm font-medium text-text-primary">
            Project Name
          </label>
          <input
            id="projectName"
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Enter project name"
            className="rounded-sm border border-border bg-bg-primary px-3 py-2 text-sm text-text-primary placeholder:text-text-muted focus:border-accent focus:outline-none focus:ring-1 focus:ring-accent"
            required
            disabled={loading}
          />
        </div>
        <button
          type="submit"
          disabled={loading}
          className="mt-2 w-full rounded-sm bg-btn-secondary px-4 py-2 text-sm font-medium text-text-btn transition-colors hover:bg-btn-secondary/90 focus:outline-none focus:ring-2 focus:ring-btn-secondary focus:ring-offset-2 disabled:opacity-50"
        >
          {loading ? 'Creating...' : 'Create'}
        </button>
      </form>
    </div>
  );
}
