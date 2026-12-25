import { http } from '@/services/http';
import type { HrDashboardOverviewVO } from './types';

export const hrOverviewApi = {
  getOverview: () => http.get<HrDashboardOverviewVO>('/hr/dashboard/overview'),
};
