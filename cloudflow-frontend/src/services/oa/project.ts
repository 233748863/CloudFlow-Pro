import request from '@/services/http';
import { normalizePage } from './common';

export interface ProjectVO {
  projectId: number;
  projectNo?: string;
  projectCode?: string;
  projectName: string;
  projectType?: string;
  ownerId?: number;
  ownerName?: string;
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
  remark?: string;
  description?: string;
  version?: number;
}

export interface ProjectTaskVO {
  taskId: number;
  projectId?: number;
  parentTaskId?: number;
  subject?: string;
  taskTitle: string;
  assigneeId?: number;
  assigneeName?: string;
  priority?: string | number;
  status?: string;
  progress?: number;
  plannedEnd?: string;
  dueDate?: string;
  plannedHours?: number;
  estimatedHours?: number;
  actualHours?: number;
  description?: string;
  version?: number;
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
  wbsTasks?: ProjectTaskVO[];
  members?: Array<Record<string, unknown>>;
  costSummary?: Record<string, unknown>;
  kpi?: Record<string, unknown>;
}

export function normalizeTaskPriority(raw?: string | number | null): string {
  if (raw === null || raw === undefined || raw === '') return 'MEDIUM';
  if (typeof raw === 'number' || /^\d+$/.test(String(raw).trim())) {
    const num = Number(raw);
    if (num <= 0) return 'URGENT';
    if (num === 1) return 'HIGH';
    if (num === 2) return 'MEDIUM';
    return 'LOW';
  }
  const upper = String(raw).trim().toUpperCase();
  if (upper === 'URGENT' || upper === 'HIGH' || upper === 'MEDIUM' || upper === 'LOW') {
    return upper;
  }
  return upper;
}

function priorityToBackendInt(raw?: string | number | null): number {
  const normalized = normalizeTaskPriority(raw);
  if (normalized === 'URGENT') return 0;
  if (normalized === 'HIGH') return 1;
  if (normalized === 'LOW') return 3;
  return 2;
}

function normalizeProject(raw: ProjectVO): ProjectVO {
  return {
    ...raw,
    projectCode: raw.projectCode || raw.projectNo,
    projectNo: raw.projectNo || raw.projectCode,
    managerId: raw.managerId ?? raw.ownerId,
    managerName: raw.managerName || raw.ownerName,
    description: raw.description ?? raw.remark,
  };
}

function toProjectBackendPayload(data: Partial<ProjectVO>): Record<string, unknown> {
  return {
    projectId: data.projectId,
    projectNo: data.projectNo ?? data.projectCode,
    projectName: data.projectName,
    projectType: data.projectType,
    ownerId: data.ownerId ?? data.managerId,
    ownerName: data.ownerName ?? data.managerName,
    deptId: data.deptId,
    deptName: data.deptName,
    customerId: data.customerId,
    customerName: data.customerName,
    startDate: data.startDate,
    endDate: data.endDate,
    budgetAmount: data.budgetAmount,
    status: data.status,
    remark: data.remark ?? data.description,
    version: data.version,
  };
}

function normalizeProjectTask(raw: ProjectTaskVO): ProjectTaskVO {
  const title = raw.taskTitle || raw.subject || (raw as unknown as { title?: string }).title || '';
  const dueRaw = raw.dueDate || raw.plannedEnd;
  const dueDate = dueRaw ? String(dueRaw).slice(0, 10) : undefined;
  return {
    ...raw,
    subject: raw.subject || title,
    taskTitle: title,
    priority: normalizeTaskPriority(raw.priority),
    dueDate,
    estimatedHours: raw.estimatedHours ?? raw.plannedHours,
  };
}

function toWbsTaskBackendPayload(data: Partial<ProjectTaskVO>): Record<string, unknown> {
  const due = data.dueDate?.trim();
  const plannedEnd = due ? (due.length === 10 ? `${due} 00:00:00` : due) : data.plannedEnd;
  return {
    taskId: data.taskId,
    projectId: data.projectId,
    parentTaskId: data.parentTaskId,
    subject: data.subject ?? data.taskTitle,
    assigneeId: data.assigneeId,
    assigneeName: data.assigneeName,
    priority: priorityToBackendInt(data.priority),
    status: data.status,
    progress: data.progress,
    plannedEnd,
    plannedHours: data.plannedHours ?? data.estimatedHours,
    description: data.description,
    version: data.version,
  };
}

export interface TimesheetVO {
  timesheetId: number;
  timesheetNo?: string;
  userId?: number;
  employeeId?: number;
  userName?: string;
  employeeName?: string;
  startDate?: string;
  endDate?: string;
  weekStartDate: string;
  weekEndDate?: string;
  totalHours?: number;
  billableHours?: number;
  status?: string;
  instanceId?: string;
  entries?: Array<{
    entryId?: number;
    detailId?: number;
    projectId: number;
    projectName?: string;
    taskId?: number;
    activityCode?: string;
    workDate: string;
    hours: number;
    billableFlag?: number;
    remark?: string;
    description?: string;
  }>;
}

function normalizeTimesheet(raw: TimesheetVO): TimesheetVO {
  const start = raw.weekStartDate || raw.startDate || '';
  const end = raw.weekEndDate || raw.endDate || undefined;
  return {
    ...raw,
    userId: raw.userId ?? raw.employeeId,
    userName: raw.userName || raw.employeeName,
    weekStartDate: start,
    weekEndDate: end,
  };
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
  listProjects: async (params?: Record<string, unknown>) => {
    const page = normalizePage<ProjectVO>(await request.get('/oa/project/list', { params }));
    return { ...page, items: page.items.map(normalizeProject) };
  },
  getWorkspace: async (id: number): Promise<ProjectWorkspaceVO> => {
    const raw = await request.get<ProjectWorkspaceVO>(`/oa/project/${id}/workspace`);
    const tasks = (raw.tasks ?? raw.wbsTasks ?? []).map(normalizeProjectTask);
    return {
      ...raw,
      project: raw.project ? normalizeProject(raw.project) : raw.project,
      tasks,
      wbsTasks: tasks,
    };
  },
  createProject: (data: Partial<ProjectVO>) =>
    request.post('/oa/project', toProjectBackendPayload(data)),
  updateProject: (data: Partial<ProjectVO>) =>
    request.put('/oa/project', toProjectBackendPayload(data)),
  deleteProjects: (ids: number[]) => request.delete(`/oa/project/${ids.join(',')}`),
  submitProject: (id: number) => request.post(`/oa/project/submit/${id}`),

  listTemplates: async (params?: Record<string, unknown>) =>
    normalizePage<ProjectTemplateVO>(await request.get('/oa/project/templates/list', { params })),
  createTemplate: (data: Partial<ProjectTemplateVO>) => request.post('/oa/project/templates', data),

  listTasks: async (params?: Record<string, unknown>) => {
    const page = normalizePage<ProjectTaskVO>(await request.get('/oa/work-task/list', { params }));
    return { ...page, items: page.items.map(normalizeProjectTask) };
  },
  createTask: (data: Partial<ProjectTaskVO>) =>
    request.post('/oa/project/wbs', toWbsTaskBackendPayload(data)),
  updateTask: (data: Partial<ProjectTaskVO>) =>
    request.put('/oa/project/wbs', toWbsTaskBackendPayload(data)),
  deleteTask: (id: number) => request.delete(`/oa/project/wbs/${id}`),

  listTimesheets: async (params?: Record<string, unknown>) => {
    const page = normalizePage<TimesheetVO>(await request.get('/oa/timesheets/list', { params }));
    return { ...page, items: page.items.map(normalizeTimesheet) };
  },
  getTimesheet: async (id: number): Promise<TimesheetVO> => {
    const res = await request.get<
      TimesheetVO | { timesheet?: TimesheetVO; details?: Array<Record<string, unknown>> }
    >(`/oa/timesheets/${id}`);
    if (res && typeof res === 'object' && 'timesheet' in res && res.timesheet) {
      const base = normalizeTimesheet(res.timesheet);
      const entries = (res.details ?? []).map((item) => ({
        entryId: Number(item.detailId ?? item.entryId ?? 0) || undefined,
        projectId: Number(item.projectId ?? 0),
        projectName: item.projectName ? String(item.projectName) : undefined,
        taskId: item.taskId ? Number(item.taskId) : undefined,
        activityCode: item.activityCode ? String(item.activityCode) : undefined,
        workDate: item.workDate ? String(item.workDate).slice(0, 10) : '',
        hours: Number(item.hours ?? 0),
        billableFlag: item.billableFlag !== undefined ? Number(item.billableFlag) : 1,
        remark: item.remark ? String(item.remark) : item.description ? String(item.description) : undefined,
      }));
      return { ...base, entries };
    }
    return normalizeTimesheet(res as TimesheetVO);
  },
  saveTimesheet: (data: Partial<TimesheetVO>) =>
    request.post('/oa/timesheets', {
      ...data,
      startDate: data.startDate ?? data.weekStartDate,
      endDate: data.endDate ?? data.weekEndDate,
    }),
  submitTimesheet: (id: number) => request.post(`/oa/timesheets/${id}/submit`),
  cancelTimesheet: (id: number) => request.post(`/oa/timesheets/${id}/cancel`),

  listActivityCatalog: async (params?: Record<string, unknown>) =>
    normalizePage<ActivityCatalogVO>(await request.get('/oa/activity-catalog/list', { params })),
  saveActivityCatalog: (data: Partial<ActivityCatalogVO>) => request.post('/oa/activity-catalog', data),
  updateActivityCatalog: (data: Partial<ActivityCatalogVO>) => request.put('/oa/activity-catalog', data),
};
