import request from '@/services/api/request';

export interface WorkplaceMetrics {
  pendingApprovals: number;
  overdueApprovals: number;
  todaySchedules: number;
  unreadMessages: number;
  unreadAnnouncements: number;
  activeRisks: number;
}

export interface WorkplaceQuickTask {
  taskId: string;
  instanceId: string;
  processNo?: string;
  title: string;
  processName?: string;
  nodeName?: string;
  startUserName?: string;
  priority?: string;
  isTimeout?: number;
  createTime?: string;
  dueTime?: string;
}

export interface WorkplaceScheduleItem {
  eventId: number;
  title: string;
  type?: string;
  isAllDay?: number;
  roomName?: string;
  joinUrl?: string;
  meetingPlatform?: string;
  status?: string;
  startTime?: string;
  endTime?: string;
}

export interface WorkplaceAnnouncementItem {
  announcementId: number;
  title: string;
  type?: string;
  priority?: string;
  isTop?: number;
  readFlag?: boolean;
  publishTime?: string;
}

export interface WorkplaceMessageItem {
  recordId: number;
  title: string;
  content?: string;
  messageCategory?: string;
  bizType?: string;
  linkUrl?: string;
  readFlag?: number;
  sendTime?: string;
}

export interface WorkplaceRiskAlertItem {
  id: number;
  businessType?: string;
  riskCode?: string;
  riskName: string;
  riskLevel?: string;
  riskStatus?: string;
  ownerName?: string;
  detectedTime?: string;
}

export interface WorkplaceShortcutItem {
  id: string;
  label: string;
  description?: string;
  path: string;
  iconKey: string;
  category?: string;
}

export interface WorkplaceDailyTrendItem {
  date: string;
  messageCount: number;
  contractAmount: number;
  contractCount: number;
  riskCount: number;
  taskCount: number;
}

export interface WorkplaceCategoryStatItem {
  key: string;
  label: string;
  count: number;
  amount?: number;
}

export interface WorkplaceBudgetUsageSummary {
  totalBudget: number;
  usedAmount: number;
  reservedAmount: number;
  availableAmount: number;
  topSubjects: WorkplaceCategoryStatItem[];
}

export interface WorkplaceAnalytics {
  dailyTrends: WorkplaceDailyTrendItem[];
  riskLevelStats: WorkplaceCategoryStatItem[];
  contractTypeStats: WorkplaceCategoryStatItem[];
  taskStatusStats: WorkplaceCategoryStatItem[];
  assetStatusStats: WorkplaceCategoryStatItem[];
  budgetUsage?: WorkplaceBudgetUsageSummary;
}

export interface WorkplaceOverviewData {
  metrics: WorkplaceMetrics;
  analytics?: WorkplaceAnalytics;
  pendingApprovals: WorkplaceQuickTask[];
  todaySchedules: WorkplaceScheduleItem[];
  announcements: WorkplaceAnnouncementItem[];
  recentMessages: WorkplaceMessageItem[];
  riskAlerts: WorkplaceRiskAlertItem[];
  shortcuts: WorkplaceShortcutItem[];
  degradedModules: string[];
}

export function getWorkplaceOverview(): Promise<WorkplaceOverviewData> {
  return request.get<WorkplaceOverviewData>('/oa/workplace/overview', { silent: true });
}
