import { api } from './api';
import type { ReviewSummary, ReviewDetail } from '@/types/dashboard';
import type { PaginatedResponse } from '@/types/api';

export function fetchReviews(params?: Record<string, string>): Promise<PaginatedResponse<ReviewSummary>> {
  return api.getPaginated<PaginatedResponse<ReviewSummary>>('/reviews', params);
}

export function fetchReviewDetail(id: string): Promise<ReviewDetail> {
  return api.get<ReviewDetail>(`/reviews/${id}`);
}
