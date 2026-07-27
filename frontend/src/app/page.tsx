import Link from 'next/link';

export default function Home() {
  return (
    <main className="flex min-h-screen items-center justify-center bg-bg-tertiary p-4">
      <div className="w-full max-w-md rounded-md bg-bg-primary p-8 text-center shadow-card">
        <h1 className="mb-2 text-2xl font-bold text-primary">SeCoMe</h1>
        <p className="mb-8 text-sm text-text-secondary">Documents Driven Collaboration Tool Service</p>
        <Link
          href="/login"
          className="block w-full rounded-md bg-[var(--color-btn-primary)] p-3 text-sm font-semibold text-white hover:opacity-90"
        >
          Login
        </Link>
      </div>
    </main>
  );
}
