import { useQuery } from '@tanstack/react-query';

import { api } from '@/lib/api';

export const useProjects = () => {
  return useQuery({
    queryKey: ['projects'],
    queryFn: () => api.get<any[]>('/api/projects/me'),
  });
};
