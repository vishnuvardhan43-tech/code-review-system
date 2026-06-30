import { useQuery } from '@tanstack/react-query';
import { fetchReviews, fetchReviewDetail } from '@/services/reviews';

export function useReviews(params?: Record<string, string>) {
  return useQuery({
    queryKey: ['reviews', params],
    queryFn: () => fetchReviews(params),
  });
}

export function useReviewDetail(id: string) {
  return useQuery({
    queryKey: ['review', id],
    queryFn: () => fetchReviewDetail(id),
    enabled: !!id,
  });
}
