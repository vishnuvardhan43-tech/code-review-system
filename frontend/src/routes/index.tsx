import { lazy, Suspense } from 'react';
import { Routes, Route } from 'react-router-dom';
import { DashboardLayout } from '@/layouts/DashboardLayout';

const OverviewPage = lazy(() => import('@/pages/Overview'));
const ReviewsPage = lazy(() => import('@/pages/Reviews'));
const ReviewDetailPage = lazy(() => import('@/pages/ReviewDetail'));
const AnalyticsPage = lazy(() => import('@/pages/Analytics'));
const MonitoringPage = lazy(() => import('@/pages/Monitoring'));
const RepositoriesPage = lazy(() => import('@/pages/Repositories'));
const SystemHealthPage = lazy(() => import('@/pages/SystemHealth'));
const SettingsPage = lazy(() => import('@/pages/Settings'));

function PageLoader() {
  return (
    <div className="flex h-96 items-center justify-center">
      <div className="h-8 w-8 animate-spin rounded-full border-2 border-primary border-t-transparent" />
    </div>
  );
}

export function AppRoutes() {
  return (
    <Suspense fallback={<PageLoader />}>
      <Routes>
        <Route element={<DashboardLayout />}>
          <Route index element={<OverviewPage />} />
          <Route path="reviews" element={<ReviewsPage />} />
          <Route path="reviews/:id" element={<ReviewDetailPage />} />
          <Route path="analytics" element={<AnalyticsPage />} />
          <Route path="monitoring" element={<MonitoringPage />} />
          <Route path="repositories" element={<RepositoriesPage />} />
          <Route path="system" element={<SystemHealthPage />} />
          <Route path="settings" element={<SettingsPage />} />
        </Route>
      </Routes>
    </Suspense>
  );
}
