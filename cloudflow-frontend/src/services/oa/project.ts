import request from '@/services/api/request';
import { normalizePage } from './common';

export interface ProjectVO {
  projectId: number;
  projectCode?: string;
  projectName: string;
  projectType?: string;
  managerId?: number;
  managerName?: string;
  deptId?: number;
  deptName?: string;
  customerId?: number;
  customerName?: string;
  startDate?: string;
  endDate?: string;
  budgetAmount?: number;
  actualCostAmount?: number;
  laborCostAmount?: number;
  grossMargin?: number;
  grossMarginRate?: number;
  progress?: number;
  status?: string;
  approvalStatus?: string;
  description?: string;
  version?: number;
}

export interface ProjectTaskVO {
  taskId: number;
  projectId?: number;
  parentTaskId?: number;
  taskTitle: string;
  assigneeId?: number;
  assigneeName?: string;
  priority?: string;
  status?: string;
  progress?: number;
  dueDate?: string;
  estimatedHours?: number;
  actualHours?: number;
}

export interface ProjectTemplateVO {
  templateId?: number;
  id?: number;
  templateName: string;
  projectType?: string;
  description?: string;
  status?: string;
}

export interface ProjectWorkspaceVO {
  project: ProjectVO;
  tasks?: ProjectTaskVO[];
  members?: Array<Record<string, unknown>>;
  costSummary?: Record<string, unknown>;
  kpi?: Record<string, unknown>;
}

export interface TimesheetVO {
  timesheetId: number;
  userId?: number;
  userName?: string;
  weekStartDate: string;
  weekEndDate?: string;
  totalHours?: number;
  billableHours?: number;
  status?: string;
  instanceId?: string;
  entries?: Array<{
    entryId?: number;
    projectId: number;
    projectName?: string;
    taskId?: number;
    activityCode?: string;
    workDate: string;
    hours: number;
    billableFlag?: number;
    remark?: string;
  }>;
}

export interface ActivityCatalogVO {
  catalogId?: number;
  id?: number;
  activityCode: string;
  activityName: string;
  defaultRate?: number;
  billableFlag?: number;
  status?: string;
}

export const oaProjectApi = {
  listProjects: async (params?: Record<string, unknown>) =>
    normalizePage<ProjectVO>(await request.get('/oa/project/list', { params })),
  getWorkspace: (id: number) => request.get<ProjectWorkspaceVO>(`/oa/project/${id}/workspace`),
  createProject: (data: Partial<ProjectVO>) => request.post('/oa/project', data),
  updateProject: (data: Partial<ProjectVO>) => request.put('/oa/project', data),
  deleteProjects: (ids: number[]) => request.delete(`/oa/project/${ids.join(',')}`),
  submitProject: (id: number) => request.post(`/oa/project/submit/${id}`),

  listTemplates: async (params?: Record<string, unknown>) =>
    normalizePage<ProjectTemplateVO>(await request.get('/oa/project/templates/list', { params })),
  createTemplate: (data: Partial<ProjectTemplateVO>) => request.post('/oa/project/templates', data),

  listTasks: async (params?: Record<string, unknown>) =>
    normalizePage<ProjectTaskVO>(await request.get('/oa/work-task/list', { params })),
  createTask: (data: Partial<ProjectTaskVO>) => request.post('/oa/work-task', data),
  updateTask: (data: Partial<ProjectTaskVO>) => request.put('/oa/work-task', data),
  deleteTask: (id: number) => request.delete(`/oa/work-task/${id}`),

  listTimesheets: async (params?: Record<string, unknown>) =>
    normalizePage<TimesheetVO>(await request.get('/oa/timesheets/list', { params })),
  getTimesheet: (id: number) => request.get<TimesheetVO>(`/oa/timesheets/${id}`),
  saveTimesheet: (data: Partial<TimesheetVO>) => request.post('/oa/timesheets', data),
  submitTimesheet: (id: number) => request.post(`/oa/timesheets/${id}/submit`),
  cancelTimesheet: (id: number) => request.post(`/oa/timesheets/${id}/cancel`),

  listActivityCatalog: async (params?: Record<string, unknown>) =>
    normalizePage<ActivityCatalogVO>(await request.get('/oa/activity-catalog/list', { params })),
  saveActivityCatalog: (data: Partial<ActivityCatalogVO>) => request.post('/oa/activity-catalog', data),
  updateActivityCatalog: (data: Partial<ActivityCatalogVO>) => request.put('/oa/activity-catalog', data),
};
