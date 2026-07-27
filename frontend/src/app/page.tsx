import Link from 'next/link';

export default function Home() {
  return (
    <main className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card w-full max-w-md rounded-md p-8 text-center">
        <h1 className="text-primary mb-2 text-2xl font-bold">SeCoMe</h1>
        <p className="text-text-secondary mb-8 text-sm">
          Documents Driven Collaboration Tool Service
        </p>
        <Link
          href="/login"
          className="block w-full rounded-md bg-(--color-btn-primary) p-3 text-sm font-semibold text-white hover:opacity-90"
        >
          Login
        </Link>
      </div>
    </main>
  );
}
