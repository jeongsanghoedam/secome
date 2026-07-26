'use client';

import { Plus, X } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';
import { useState } from 'react';

export default function DashboardPage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();
  const [showModal, setShowModal] = useState(false);
  const [title, setTitle] = useState('');
  const [startAt, setStartAt] = useState('');
  const [loading, setLoading] = useState(false);
  const [showMemberModal, setShowMemberModal] = useState(false);
  const [memberId, setMemberId] = useState('');
  const [memberLoading, setMemberLoading] = useState(false);
  const handleLogout = async () => {
    document.cookie = 'accessToken=; Max-Age=0; path=/';
    try {
      await fetch('/api/auth/logout', { method: 'POST' });
    } catch (e) {
      console.error('Logout API failed', e);
    }
    router.push('/login');
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    try {
      const token = document.cookie.split('accessToken=')[1]?.split(';')[0];
      const res = await fetch('/api/meetings', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ projectId: Number(projectId), title, startAt, sessions: [] }),
      });
      if (res.ok) {
        setShowModal(false);
        setTitle('');
        setStartAt('');
        // SidebarBody가 자동으로 re-fetch하게 하려면 router.refresh()
        router.refresh();
      }
    } finally {
      setLoading(false);
    }
  };

  const handleAddMember = async (e: React.FormEvent) => {
    e.preventDefault();
    setMemberLoading(true);
    try {
      const token = document.cookie.split('accessToken=')[1]?.split(';')[0];
      const res = await fetch(`/api/projects/${projectId}/members`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` },
        body: JSON.stringify({ memberId: Number(memberId) }),
      });
      if (res.ok) {
        setShowMemberModal(false);
        setMemberId('');
        alert('멤버가 추가되었습니다.');
      } else {
        alert('멤버 추가에 실패했습니다.');
      }
    } finally {
      setMemberLoading(false);
    }
  };

  return (
    <main className="bg-bg-tertiary flex min-h-screen items-center justify-center p-4">
      <div className="bg-bg-primary shadow-card w-full max-w-md rounded-md p-8 text-center">
        <h1 className="text-text-primary mb-8 text-2xl font-bold">Dashboard</h1>

        <button
          onClick={() => setShowModal(true)}
          className="bg-accent hover:bg-accent-hover mb-3 flex w-full items-center justify-center gap-2 rounded-md px-4 py-3 text-sm font-semibold text-white"
        >
          <Plus size={16} />
          회의 만들기
        </button>

        <button
          onClick={() => setShowMemberModal(true)}
          className="border-accent text-accent hover:bg-accent/10 mb-6 flex w-full items-center justify-center gap-2 rounded-md border bg-transparent px-4 py-3 text-sm font-semibold"
        >
          <Plus size={16} />
          멤버 추가하기
        </button>

        <button
          onClick={handleLogout}
          className="border-error text-error hover:bg-error/10 w-full rounded-md border px-4 py-2 text-sm font-medium"
        >
          Logout
        </button>
      </div>

      {/* 회의 생성 모달 */}
      {showModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40">
          <div className="bg-bg-primary shadow-card w-full max-w-sm rounded-lg p-6">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-text-primary text-base font-semibold">새 회의 만들기</h2>
              <button onClick={() => setShowModal(false)}>
                <X size={18} className="text-text-secondary" />
              </button>
            </div>
            <form onSubmit={handleCreate} className="flex flex-col gap-3">
              <input
                required
                placeholder="회의 제목"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                className="border-border text-text-primary placeholder:text-text-muted focus:border-accent rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
              <input
                required
                type="datetime-local"
                value={startAt}
                onChange={(e) => setStartAt(new Date(e.target.value).toISOString())}
                className="border-border text-text-primary focus:border-accent rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
              <button
                type="submit"
                disabled={loading}
                className="bg-accent hover:bg-accent-hover rounded-md px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {loading ? '생성 중...' : '만들기'}
              </button>
            </form>
          </div>
        </div>
      )}

      {/* 멤버 추가 모달 */}
      {showMemberModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40">
          <div className="bg-bg-primary shadow-card w-full max-w-sm rounded-lg p-6">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-text-primary text-base font-semibold">멤버 추가</h2>
              <button onClick={() => setShowMemberModal(false)}>
                <X size={18} className="text-text-secondary" />
              </button>
            </div>
            <form onSubmit={handleAddMember} className="flex flex-col gap-3">
              <input
                required
                type="number"
                placeholder="멤버 ID 입력"
                value={memberId}
                onChange={(e) => setMemberId(e.target.value)}
                className="border-border text-text-primary placeholder:text-text-muted focus:border-accent rounded-md border px-3 py-2 text-sm focus:outline-none"
              />
              <button
                type="submit"
                disabled={memberLoading}
                className="bg-accent hover:bg-accent-hover rounded-md px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
              >
                {memberLoading ? '추가 중...' : '추가하기'}
              </button>
            </form>
          </div>
        </div>
      )}
    </main>
  );
}
