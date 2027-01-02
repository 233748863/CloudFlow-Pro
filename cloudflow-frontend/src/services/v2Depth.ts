import request from '@/services/http';

export interface GanttBarVO {
  taskId: number;
  taskNo?: string;
  subject: string;
  parentTaskId?: number;
  isMilestone: boolean;
  status?: string;
  assigneeId?: number;
  assigneeName?: string;
  plannedStart: string;
  plannedEnd: string;
  durationDays: number;
  plannedHours: number;
  actualHours: number;
  progress: number;
  earlyStartDay: number;
  earlyFinishDay: number;
  lateStartDay: number;
  lateFinishDay: number;
  totalFloatDays: number;
  critical: boolean;
}

export interface ProjectGanttCpmVO {
  projectId: number;
  projectStartDate: string;
  criticalDurationDays: number;
  hasCycle: boolean;
  criticalPathTaskIds: number[];
  tasks: GanttBarVO[];
  dependencies: Array<{ dependencyId: number; predecessorTaskId: number; successorTaskId: number; dependencyType: string; lagDays: number }>;
}

export interface ProjectWorkloadVO {
  projectId: number;
  totalPlannedHours: number;
  totalActualHours: number;
  overloadedMemberCount: number;
  members: Array<{
    assigneeId?: number;
    assigneeName: string;
    taskCount: number;
    criticalTaskCount: number;
    plannedHours: number;
    actualHours: number;
    capacityHours: number;
    utilizationPct: number;
    overloaded: boolean;
  }>;
}

export interface OkrKrVO {
  krId: number;
  objectiveId: number;
  title: string;
  metricUnit: string;
  startValue: number;
  targetValue: number;
  currentValue: number;
  weightPct: number;
  progressPct: number;
  ownerName?: string;
  lastCheckinNote?: string;
  lastCheckinTime?: string;
}

export interface OkrObjectiveNodeVO {
  objectiveId: number;
  cycleName: string;
  levelType: 'COMPANY' | 'DEPT' | 'PERSONAL' | string;
  parentObjectiveId?: number;
  ownerId: number;
  ownerName: string;
  title: string;
  description?: string;
  progressPct: number;
  confidenceScore: number;
  status: string;
  keyResults: OkrKrVO[];
  children: OkrObjectiveNodeVO[];
}

export interface LmsQuizQuestion {
  questionId: string;
  prompt: string;
  options: string[];
  correctOption: string;
  points: number;
}

export interface LmsCourseVO {
  courseId: number;
  courseCode: string;
  title: string;
  category: string;
  instructor?: string;
  durationMinutes: number;
  passScore: number;
  mandatory: boolean;
  contentMarkdown?: string;
  questions: LmsQuizQuestion[];
  status: string;
}

export interface LmsEnrollmentVO {
  enrollmentId: number;
  courseId: number;
  employeeName: string;
  progressPct: number;
  examScore?: number;
  passed: boolean;
  attemptCount: number;
  tabSwitchCount: number;
  status: string;
}

export interface ProcessMiningDfgVO {
  processKey?: string;
  windowDays: number;
  totalInstances: number;
  completedInstances: number;
  avgCycleTimeMinutes: number;
  reworkRatePct: number;
  topBottleneckNodeName?: string;
  nodes: Array<{
    nodeKey: string;
    nodeName: string;
    executionCount: number;
    avgDurationMinutes: number;
    p95DurationMinutes: number;
    timeoutCount: number;
    rejectCount: number;
    rejectRatePct: number;
    bottleneckScore: number;
  }>;
  edges: Array<{
    sourceNodeKey: string;
    targetNodeKey: string;
    frequency: number;
    avgTransitionMinutes: number;
    reworkEdge: boolean;
  }>;
}

export interface CrmFieldCheckinVO {
  checkinId: number;
  customerId: number;
  customerName?: string;
  userName: string;
  visitType: string;
  latitude: number;
  longitude: number;
  address?: string;
  distanceMeters?: number;
  geofenceValid: boolean;
  visitSummary?: string;
  nextStep?: string;
  checkinTime: string;
}

export const v2DepthApi = {
  getProjectGanttCpm: (projectId: number) =>
    request.get<ProjectGanttCpmVO>(`/oa/project/${projectId}/gantt-cpm`),
  getProjectWorkload: (projectId: number) =>
    request.get<ProjectWorkloadVO>(`/oa/project/${projectId}/workload`),

  getOkrTree: (cycleName?: string) =>
    request.get<OkrObjectiveNodeVO[]>('/hr/okr/tree', { params: { cycleName } }),
  createOkrObjective: (data: {
    cycleName: string;
    levelType: string;
    parentObjectiveId?: number;
    title: string;
    description?: string;
    confidenceScore?: number;
  }) => request.post<OkrObjectiveNodeVO>('/hr/okr/objectives', data),
  addOkrKr: (objectiveId: number, data: { title: string; metricUnit?: string; startValue?: number; targetValue: number; weightPct?: number }) =>
    request.post<OkrKrVO>(`/hr/okr/objectives/${objectiveId}/key-results`, data),
  checkinOkrKr: (krId: number, data: { currentValue: number; confidenceScore?: number; note?: string }) =>
    request.post<OkrKrVO>(`/hr/okr/key-results/${krId}/checkin`, data),

  listLmsCourses: () => request.get<LmsCourseVO[]>('/hr/lms/courses'),
  createLmsCourse: (data: {
    title: string;
    category?: string;
    instructor?: string;
    durationMinutes?: number;
    passScore?: number;
    mandatory?: boolean;
    contentMarkdown?: string;
    questions?: LmsQuizQuestion[];
  }) => request.post<LmsCourseVO>('/hr/lms/courses', data),
  listMyLmsEnrollments: () => request.get<LmsEnrollmentVO[]>('/hr/lms/enrollments/mine'),
  submitLmsExam: (courseId: number, answers: Record<string, string>, tabSwitchCount: number) =>
    request.post<{ score: number; passScore: number; passed: boolean; cheatFlagged: boolean; message: string }>(
      `/hr/lms/courses/${courseId}/exam/submit`,
      { answers, tabSwitchCount },
    ),

  getWorkflowDfg: (params?: { processKey?: string; days?: number }) =>
    request.get<ProcessMiningDfgVO>('/workflow/mining/dfg', { params }),

  lookupAssetByCode: (assetCode: string) =>
    request.get<{ assetId: number; assetCode: string; assetName: string; status: string; location?: string; custodianName?: string }>(
      '/oa/asset/by-code',
      { params: { assetCode } },
    ),
  scanAssetStocktake: (stocktakeId: number, data: { assetCode: string; checkResult: string; actualLocation?: string; remark?: string }) =>
    request.post(`/oa/asset/stocktake/${stocktakeId}/scan`, data),

  listCrmFieldCheckins: (customerId?: number) =>
    request.get<CrmFieldCheckinVO[]>('/crm/activity/field-checkins', { params: { customerId } }),
  createCrmFieldCheckin: (data: {
    customerId: number;
    visitType: string;
    latitude: number;
    longitude: number;
    address?: string;
    visitSummary?: string;
    nextStep?: string;
  }) => request.post<CrmFieldCheckinVO>('/crm/activity/field-checkins', data),
};
