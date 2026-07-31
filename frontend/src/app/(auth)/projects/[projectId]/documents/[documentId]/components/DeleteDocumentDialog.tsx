'use client';

import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useRouter } from 'next/navigation';

import { Button, Dialog, dialog, toast } from '@/components/common';
import {
  DOC_ERROR_MESSAGES,
  DOCUMENT_QUERY_KEY,
  DocumentDetail,
  TREE_QUERY_KEY,
} from '@/hooks/useDocuments';
import { api, ApiError } from '@/lib/api';

export function DeleteDocumentDialog({ document }: { document: DocumentDetail }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const { projectId } = useParams<{ projectId: string }>();

  const { mutate: deleteDocument, isPending: loading } = useMutation({
    mutationFn: () => api.delete(`/api/documents/${document.id}`),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: TREE_QUERY_KEY(projectId) });
      queryClient.removeQueries({ queryKey: DOCUMENT_QUERY_KEY(document.id) });
      toast.success('문서를 삭제했습니다.');
      dialog.close();
      router.replace(`/projects/${projectId}/documents`);
    },
    onError: (error) => {
      const code = error instanceof ApiError ? (error.code ?? '') : '';
      toast.error(DOC_ERROR_MESSAGES[code] ?? '문서 삭제에 실패했습니다.');
    },
  });

  return (
    <Dialog>
      <Dialog.Header>문서 삭제</Dialog.Header>
      <Dialog.Body>
        <p className="text-text-secondary text-sm">
          <span className="text-text-primary font-medium">&lsquo;{document.title}&rsquo;</span>{' '}
          문서를 삭제할까요? 삭제한 문서는 되돌릴 수 없습니다.
        </p>
      </Dialog.Body>
      <Dialog.Footer>
        <Button variant="outline" onClick={() => dialog.close()}>
          취소
        </Button>
        <Button variant="danger" isLoading={loading} onClick={() => deleteDocument()}>
          삭제하기
        </Button>
      </Dialog.Footer>
    </Dialog>
  );
}
