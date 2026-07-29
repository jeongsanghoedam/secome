'use client';

import { FileText } from 'lucide-react';
import { useParams, useRouter } from 'next/navigation';

import { Button } from '@/components/common';

export default function DocumentsPage() {
  const router = useRouter();
  const { projectId } = useParams<{ projectId: string }>();

  const handleCreateDocument = () => {
    router.push(`/projects/${projectId}/documents/write`);
  };

  return (
    <main className="bg-bg-tertiary flex min-h-screen flex-col items-center justify-center gap-4 p-4">
      <FileText className="text-text-muted" size={40} strokeWidth={1.5} />
      <p className="text-text-secondary text-sm">아직 작성된 문서가 없습니다.</p>
      <Button onClick={handleCreateDocument} className="flex gap-2">
        <FileText size={16} /> 문서 작성하기
      </Button>
    </main>
  );
}
