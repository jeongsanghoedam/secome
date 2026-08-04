import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { api } from '@/lib/api';

export interface ReferenceDocument {
  documentId: string;
}

export const MEETING_DOCUMENTS_QUERY_KEY = (meetingId: string | number) => [
  'meetingDocuments',
  String(meetingId),
];

/** 회의 참고 문서 목록. PUT 은 부분 수정이 아니라 전체 교체(replace)다. */
export const useMeetingDocuments = (meetingId: string | undefined) => {
  const queryClient = useQueryClient();

  const query = useQuery({
    queryKey: MEETING_DOCUMENTS_QUERY_KEY(meetingId ?? ''),
    queryFn: () => api.get<ReferenceDocument[]>(`/api/meetings/${meetingId}/documents`),
    enabled: !!meetingId,
  });

  const mutation = useMutation({
    mutationFn: (documentIds: string[]) =>
      api.put<ReferenceDocument[]>(`/api/meetings/${meetingId}/documents`, { documentIds }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: MEETING_DOCUMENTS_QUERY_KEY(meetingId ?? '') });
    },
  });

  return { ...query, saveDocuments: mutation.mutate, isSaving: mutation.isPending };
};
