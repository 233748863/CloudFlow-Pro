import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBriefcase,
  IconChartBar,
  IconChecklist,
  IconEdit,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconTemplate,
  IconTrash,
  IconUsers,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { ProjectFlow } from '@/components/ui/project-flow';
import { TaskBoard, type TaskBoardCard, type TaskBoardLabel, type TaskBoardStatus } from '@/components/ui/task-board';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { MobileListCard } from '@/components/mobile';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type StatusMeta } from '@/services/oa/common';
import {
  normalizeTaskPriority,
  oaProjectApi,
  type ProjectTaskVO,
  type ProjectTemplateVO,
  type ProjectVO,
} from '@/services/oa/project';

const PROJECT_STATUS_META: Record<string, StatusMeta> = {
  PLANNING: { label: '规划中', tone: 'info' },
  APPROVED: { label: '已立项', tone: 'success' },
  IN_PROGRESS: { label: '进行中', tone: 'brand' },
  ON_HOLD: { label: '已暂停', tone: 'warning' },
  COMPLETED: { label: '已结项', tone: 'success' },
  CLOSED: { label: '已关闭', tone: 'neutral' },
  NOT_STARTED: { label: '未开始', tone: 'neutral' },
  TODO: { label: '待开始', tone: 'neutral' },
  DOING: { label: '进行中', tone: 'info' },
  DONE: { label: '已完成', tone: 'success' },
  BLOCKED: { label: '已阻塞', tone: 'danger' },
};

const COST_SUMMARY_LABELS: Record<string, string> = {
  expenseAmount: '报销费用',
  purchaseAmount: '采购成本',
  paymentAmount: '付款成本',
  totalAmount: '成本合计',
  laborAmount: '人工成本',
  otherAmount: '其他成本',
  billableAmount: '可计费金额',
  billedAmount: '已开票金额',
};

const PROJECT_TYPE_LABELS: Record<string, string> = {
  DELIVERY: '客户交付',
  INTERNAL: '内部研发',
  CONSULTING: '咨询实施',
  OPERATION: '运维托管',
};

const PRIORITY_META: Record<string, { label: string; tone: BadgeTone }> = {
  HIGH: { label: '高', tone: 'danger' },
  URGENT: { label: '紧急', tone: 'danger' },
  MEDIUM: { label: '中', tone: 'warning' },
  LOW: { label: '低', tone: 'neutral' },
};

function mapTone(tone: string): BadgeTone {
  if (tone === 'brand') return 'purple';
  if (
    tone === 'info' ||
    tone === 'success' ||
    tone === 'warning' ||
    tone === 'danger' ||
    tone === 'purple'
  ) {
    return tone;
  }
  return 'neutral';
}

function pickStr(record: Record<string, unknown>, keys: string[], fallback = '-'): string {
  for (const key of keys) {
    const val = record[key];
    if (val !== null && val !== undefined && String(val).trim() !== '') {
      return String(val);
    }
  }
  return fallback;
}

function formatPercent(val?: number | null): string {
  if (val === null || val === undefined || Number.isNaN(Number(val))) return '-';
  const num = Number(val);
  return `${num.toFixed(1)}%`;
}

interface ProjectFormState {
  projectId?: number;
  projectCode: string;
  projectName: string;
  projectType: string;
  managerName: string;
  deptName: string;
  customerName: string;
  startDate: string;
  endDate: string;
  budgetAmount: string;
  status: string;
  description: string;
  version?: number;
}

const EMPTY_PROJECT_FORM: ProjectFormState = {
  projectCode: '',
  projectName: '',
  projectType: 'DELIVERY',
  managerName: '',
  deptName: '',
  customerName: '',
  startDate: '',
  endDate: '',
  budgetAmount: '',
  status: 'PLANNING',
  description: '',
};

interface TaskFormState {
  taskId?: number;
  taskTitle: string;
  assigneeName: string;
  priority: string;
  status: string;
  progress: string;
  dueDate: string;
  estimatedHours: string;
}

const EMPTY_TASK_FORM: TaskFormState = {
  taskTitle: '',
  assigneeName: '',
  priority: 'MEDIUM',
  status: 'TODO',
  progress: '0',
  dueDate: '',
  estimatedHours: '8',
};

interface TemplateFormState {
  templateName: string;
  projectType: string;
  description: string;
  status: string;
}

export default function ProjectWorkspacePage({ defaultTab = 'projects' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['projects', 'board', 'templates']);
  const isMobile = useBreakpoint() === 'mobile';
  const [mobileBoardStatus, setMobileBoardStatus] = React.useState<string>('ALL');

  // Projects list state
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // Project CRUD dialogs
  const [projectDialogOpen, setProjectDialogOpen] = React.useState(false);
  const [projectForm, setProjectForm] = React.useState<ProjectFormState>(EMPTY_PROJECT_FORM);
  const [deleteProjectTarget, setDeleteProjectTarget] = React.useState<ProjectVO | null>(null);

  // Project Read-only Workspace Drawer
  const [drawerProjectId, setDrawerProjectId] = React.useState<number | null>(null);
  const [drawerTab, setDrawerTab] = React.useState('overview');

  // Task CRUD inside drawer
  const [taskDialogOpen, setTaskDialogOpen] = React.useState(false);
  const [taskForm, setTaskForm] = React.useState<TaskFormState>(EMPTY_TASK_FORM);
  const [deleteTaskTarget, setDeleteTaskTarget] = React.useState<ProjectTaskVO | null>(null);

  // Templates tab
  const [templatePageNum, setTemplatePageNum] = React.useState(1);
  const [templateDialogOpen, setTemplateDialogOpen] = React.useState(false);
  const [templateForm, setTemplateForm] = React.useState<TemplateFormState>({
    templateName: '',
    projectType: 'DELIVERY',
    description: '',
    status: 'ACTIVE',
  });

  // Queries
  const projectsQuery = useQuery({
    queryKey: ['oa', 'project', 'list', keyword, statusFilter, pageNum, pageSize],
    queryFn: () =>
      oaProjectApi.listProjects({
        projectName: keyword.trim() || undefined,
        keyword: keyword.trim() || undefined,
        status: statusFilter || undefined,
        pageNum,
        pageSize,
      }),
  });

  const workspaceQuery = useQuery({
    queryKey: ['oa', 'project', 'workspace', drawerProjectId],
    queryFn: () => oaProjectApi.getWorkspace(drawerProjectId!),
    enabled: drawerProjectId !== null,
  });

  const templatesQuery = useQuery({
    queryKey: ['oa', 'project', 'templates', templatePageNum],
    queryFn: () => oaProjectApi.listTemplates({ pageNum: templatePageNum, pageSize: 20 }),
    enabled: activeTab === 'templates',
  });

  // Mutations - Project
  const saveProjectMutation = useMutation({
    mutationFn: async (form: ProjectFormState) => {
      const payload: Partial<ProjectVO> = {
        projectId: form.projectId,
        projectCode: form.projectCode.trim() || undefined,
        projectName: form.projectName.trim(),
        projectType: form.projectType || 'DELIVERY',
        managerName: form.managerName.trim() || undefined,
        deptName: form.deptName.trim() || undefined,
        customerName: form.customerName.trim() || undefined,
        startDate: form.startDate || undefined,
        endDate: form.endDate || undefined,
        budgetAmount: form.budgetAmount ? Number(form.budgetAmount) : undefined,
        status: form.status || 'PLANNING',
        description: form.description.trim() || undefined,
        version: form.version,
      };
      if (form.projectId) {
        return oaProjectApi.updateProject(payload);
      }
      return oaProjectApi.createProject(payload);
    },
    onSuccess: () => {
      toast.success(projectForm.projectId ? '项目信息已更新' : '项目创建成功');
      setProjectDialogOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'project', 'list'] });
      if (drawerProjectId) {
        queryClient.invalidateQueries({ queryKey: ['oa', 'project', 'workspace', drawerProjectId] });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存项目失败')),
  });

  const deleteProjectMutation = useMutation({
    mutationFn: (id: number) => oaProjectApi.deleteProjects([id]),
    onSuccess: () => {
      toast.success('项目已删除');
      if (deleteProjectTarget && drawerProjectId === deleteProjectTarget.projectId) {
        setDrawerProjectId(null);
      }
      setDeleteProjectTarget(null);
      queryClient.invalidateQueries({ queryKey: ['oa', 'project', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除项目失败')),
  });

  const submitProjectMutation = useMutation({
    mutationFn: (id: number) => oaProjectApi.submitProject(id),
    onSuccess: () => {
      toast.success('项目立项已提交审批');
      queryClient.invalidateQueries({ queryKey: ['oa', 'project'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交立项审批失败')),
  });

  // Mutations - Task
  const saveTaskMutation = useMutation({
    mutationFn: async (form: TaskFormState) => {
      if (!drawerProjectId) throw new Error('未选择项目');
      const payload: Partial<ProjectTaskVO> = {
        taskId: form.taskId,
        projectId: drawerProjectId,
        taskTitle: form.taskTitle.trim(),
        assigneeName: form.assigneeName.trim() || undefined,
        priority: form.priority || 'MEDIUM',
        status: form.status || 'TODO',
        progress: form.progress ? Number(form.progress) : 0,
        dueDate: form.dueDate || undefined,
        estimatedHours: form.estimatedHours ? Number(form.estimatedHours) : undefined,
      };
      if (form.taskId) {
        return oaProjectApi.updateTask(payload);
      }
      return oaProjectApi.createTask(payload);
    },
    onSuccess: () => {
      toast.success(taskForm.taskId ? 'WBS 任务已更新' : 'WBS 任务已创建');
      setTaskDialogOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'project', 'workspace', drawerProjectId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存 WBS 任务失败')),
  });

  const deleteTaskMutation = useMutation({
    mutationFn: (taskId: number) => oaProjectApi.deleteTask(taskId),
    onSuccess: () => {
      toast.success('WBS 任务已删除');
      setDeleteTaskTarget(null);
      queryClient.invalidateQueries({ queryKey: ['oa', 'project', 'workspace', drawerProjectId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除任务失败')),
  });

  // Mutations - Template
  const createTemplateMutation = useMutation({
    mutationFn: () =>
      oaProjectApi.createTemplate({
        templateName: templateForm.templateName.trim(),
        projectType: templateForm.projectType,
        description: templateForm.description.trim() || undefined,
        status: templateForm.status,
      }),
    onSuccess: () => {
      toast.success('项目模板已创建');
      setTemplateDialogOpen(false);
      setTemplateForm({ templateName: '', projectType: 'DELIVERY', description: '', status: 'ACTIVE' });
      queryClient.invalidateQueries({ queryKey: ['oa', 'project', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建项目模板失败')),
  });

  // Handlers
  const openCreateProject = () => {
    setProjectForm(EMPTY_PROJECT_FORM);
    setProjectDialogOpen(true);
  };

  const openEditProject = (project: ProjectVO) => {
    setProjectForm({
      projectId: project.projectId,
      projectCode: project.projectCode ?? '',
      projectName: project.projectName ?? '',
      projectType: project.projectType ?? 'DELIVERY',
      managerName: project.managerName ?? '',
      deptName: project.deptName ?? '',
      customerName: project.customerName ?? '',
      startDate: project.startDate ?? '',
      endDate: project.endDate ?? '',
      budgetAmount:
        project.budgetAmount !== undefined && project.budgetAmount !== null
          ? String(project.budgetAmount)
          : '',
      status: project.status ?? 'PLANNING',
      description: project.description ?? '',
      version: project.version,
    });
    setProjectDialogOpen(true);
  };

  const openCreateTask = () => {
    setTaskForm(EMPTY_TASK_FORM);
    setTaskDialogOpen(true);
  };

  const openEditTask = (task: ProjectTaskVO) => {
    setTaskForm({
      taskId: task.taskId,
      taskTitle: task.taskTitle ?? task.subject ?? '',
      assigneeName: task.assigneeName ?? '',
      priority: normalizeTaskPriority(task.priority),
      status: task.status ?? 'NOT_STARTED',
      progress: task.progress !== undefined && task.progress !== null ? String(task.progress) : '0',
      dueDate: task.dueDate ?? '',
      estimatedHours:
        task.estimatedHours !== undefined && task.estimatedHours !== null
          ? String(task.estimatedHours)
          : '',
    });
    setTaskDialogOpen(true);
  };

  // Columns
  const projectColumns: DataTableColumn<ProjectVO>[] = [
    {
      key: 'projectName',
      title: '项目名称 / 编号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.projectName}</div>
          <div className="truncate text-[11px] text-muted-foreground">
            {row.projectCode || `PRJ-${row.projectId}`}
            {row.customerName ? ` · ${row.customerName}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'projectType',
      title: '类型',
      width: 96,
      render: (row) => (
        <Badge tone="neutral">
          {PROJECT_TYPE_LABELS[row.projectType || ''] ?? row.projectType ?? '-'}
        </Badge>
      ),
    },
    {
      key: 'manager',
      title: '项目经理 / 部门',
      width: 150,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.managerName || '-'}</div>
          <div className="truncate text-[11px] text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'budget',
      title: '预算 / 实际成本',
      align: 'right',
      width: 160,
      render: (row) => (
        <div className="tabular-nums">
          <div className="font-medium text-foreground">{formatMoney(row.budgetAmount)}</div>
          <div className="text-[11px] text-muted-foreground">
            实际 {formatMoney(row.actualCostAmount)}
          </div>
        </div>
      ),
    },
    {
      key: 'margin',
      title: '毛利率 / 进度',
      width: 130,
      render: (row) => (
        <div className="space-y-1 text-xs tabular-nums">
          <div className="flex items-center justify-between text-[11px]">
            <span className="text-muted-foreground">毛利 {formatPercent(row.grossMarginRate)}</span>
            <span className="font-medium text-foreground">{row.progress ?? 0}%</span>
          </div>
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-muted">
            <div
              className="h-full rounded-full bg-primary transition-all"
              style={{ width: `${Math.min(100, Math.max(0, Number(row.progress ?? 0)))}%` }}
            />
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, PROJECT_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 165,
      align: 'right',
      render: (row) => {
        const approvalSt = (row.approvalStatus || 'DRAFT').toUpperCase();
        const canSubmit = approvalSt === 'DRAFT' || approvalSt === 'REJECTED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            {canSubmit ? (
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={submitProjectMutation.isPending}
                onClick={() => submitProjectMutation.mutate(row.projectId)}
              >
                <IconSend className="size-3" stroke={1.75} />
                立项
              </Button>
            ) : null}
            <Button
              type="button"
              variant="ghost"
              size="icon-xs"
              onClick={() => openEditProject(row)}
              title="编辑项目"
            >
              <IconEdit className="size-3.5" stroke={1.75} />
            </Button>
            <Button
              type="button"
              variant="ghost"
              size="icon-xs"
              className="text-destructive hover:text-destructive"
              onClick={() => setDeleteProjectTarget(row)}
              title="删除项目"
            >
              <IconTrash className="size-3.5" stroke={1.75} />
            </Button>
          </div>
        );
      },
    },
  ];

  const taskColumns: DataTableColumn<ProjectTaskVO>[] = [
    {
      key: 'taskTitle',
      title: 'WBS 任务名称',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.taskTitle}</div>
          <div className="text-[11px] text-muted-foreground">
            负责人：{row.assigneeName || '未指派'} · 截止 {row.dueDate || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'priority',
      title: '优先级',
      width: 75,
      render: (row) => {
        const normalized = normalizeTaskPriority(row.priority);
        const meta = PRIORITY_META[normalized];
        return <Badge tone={meta?.tone ?? 'neutral'}>{meta?.label ?? (normalized || '-')}</Badge>;
      },
    },
    {
      key: 'hours',
      title: '预估 / 实际工时',
      width: 115,
      align: 'right',
      render: (row) => (
        <span className="tabular-nums text-xs text-muted-foreground">
          {row.estimatedHours ?? 0}h / {row.actualHours ?? 0}h
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 88,
      render: (row) => {
        const meta = getStatusMeta(row.status, PROJECT_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 80,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            onClick={() => openEditTask(row)}
            title="编辑任务"
          >
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            className="text-destructive hover:text-destructive"
            onClick={() => setDeleteTaskTarget(row)}
            title="删除任务"
          >
            <IconTrash className="size-3.5" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const memberColumns: DataTableColumn<Record<string, unknown>>[] = [
    {
      key: 'name',
      title: '成员姓名',
      render: (row) => (
        <span className="font-medium text-foreground">
          {pickStr(row, ['userName', 'memberName', 'nickName', 'name'])}
        </span>
      ),
    },
    {
      key: 'role',
      title: '项目角色',
      width: 120,
      render: (row) => (
        <Badge tone="info">{pickStr(row, ['roleName', 'projectRole', 'role'])}</Badge>
      ),
    },
    {
      key: 'dept',
      title: '所属部门',
      render: (row) => (
        <span className="text-muted-foreground">{pickStr(row, ['deptName', 'department'])}</span>
      ),
    },
    {
      key: 'allocation',
      title: '投入占比 / 工时',
      width: 130,
      align: 'right',
      render: (row) => (
        <span className="tabular-nums text-muted-foreground">
          {pickStr(row, ['allocationRate', 'loggedHours', 'hours'])}
        </span>
      ),
    },
  ];

  const templateColumns: DataTableColumn<ProjectTemplateVO>[] = [
    {
      key: 'templateName',
      title: '模板名称',
      render: (row) => <span className="font-medium text-foreground">{row.templateName}</span>,
    },
    {
      key: 'projectType',
      title: '适用项目类型',
      width: 130,
      render: (row) => (
        <Badge tone="info">
          {PROJECT_TYPE_LABELS[row.projectType || ''] ?? row.projectType ?? '-'}
        </Badge>
      ),
    },
    {
      key: 'description',
      title: '模板说明',
      render: (row) => <span className="text-muted-foreground">{row.description || '-'}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status || 'ACTIVE');
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
  ];

  const workspace = workspaceQuery.data;
  const wsProject = workspace?.project;
  const projectList = projectsQuery.data?.items ?? [];
  const featuredProject = wsProject ?? projectList[0];

  const featuredWorkspaceQuery = useQuery({
    queryKey: ['oa', 'project', 'workspace', featuredProject?.projectId],
    queryFn: () => oaProjectApi.getWorkspace(featuredProject!.projectId),
    enabled: Boolean(featuredProject?.projectId) && drawerProjectId === null,
    staleTime: 30_000,
  });

  const flowWorkspace = workspace ?? featuredWorkspaceQuery.data;

  const projectBoardStatuses: TaskBoardStatus[] = [
    { id: 'PLANNING', label: '规划中', dotColor: 'var(--aui-blue)' },
    { id: 'IN_PROGRESS', label: '进行中', dotColor: 'var(--aui-purple)' },
    { id: 'ON_HOLD', label: '已暂停', dotColor: 'var(--aui-orange)' },
    { id: 'COMPLETED', label: '已结项', dotColor: 'var(--aui-success)' },
  ];

  const projectBoardLabels: TaskBoardLabel[] = [
    { id: 'DELIVERY', label: '客户交付', color: 'var(--aui-blue)' },
    { id: 'INTERNAL', label: '内部研发', color: 'var(--aui-purple)' },
    { id: 'CONSULTING', label: '咨询实施', color: 'var(--aui-teal)' },
    { id: 'OPERATION', label: '运维托管', color: 'var(--aui-orange)' },
  ];

  const projectBoardCards: TaskBoardCard[] = projectList.map((p) => ({
    id: String(p.projectId),
    key: p.projectCode || `PRJ-${p.projectId}`,
    title: p.projectName,
    status: p.status || 'PLANNING',
    labels: p.projectType ? [p.projectType] : [],
    assignee: p.managerName || undefined,
    subText: p.customerName || p.deptName || '内部协同项目',
    metaText: p.budgetAmount ? `预算 ${formatMoney(p.budgetAmount)}` : p.endDate || '',
    payload: p,
  }));

  const moveProjectStatusMutation = useMutation({
    mutationFn: ({ project, nextStatus }: { project: ProjectVO; nextStatus: string }) =>
      oaProjectApi.updateProject({
        projectId: project.projectId,
        projectName: project.projectName,
        projectCode: project.projectCode,
        projectType: project.projectType,
        status: nextStatus,
        version: project.version,
      }),
    onSuccess: () => {
      toast.success('项目状态已更新');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'project'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '拖拽更新项目状态失败')),
  });

  const quickAddProjectMutation = useMutation({
    mutationFn: ({ statusId, title }: { statusId: string; title: string }) =>
      oaProjectApi.createProject({
        projectName: title,
        projectType: 'DELIVERY',
        status: statusId,
      }),
    onSuccess: () => {
      toast.success('项目已快速创建');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'project'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '快速新建项目失败')),
  });

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="项目交付与毛利工作台"
        badge={
          <Badge
            tone="info"
            count={activeTab === 'projects' ? (projectsQuery.data?.total ?? 0) : (templatesQuery.data?.total ?? 0)}
            max={9999}
          />
        }
        actions={
          <>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => queryClient.invalidateQueries({ queryKey: ['oa', 'project'] })}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'projects' ? (
              <Button type="button" size="sm" onClick={openCreateProject}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建项目
              </Button>
            ) : (
              <Button type="button" size="sm" onClick={() => setTemplateDialogOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建项目模板
              </Button>
            )}
          </>
        }
      />

      <Tabs
        value={activeTab}
        onValueChange={(v) => setActiveTab(String(v))}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="projects">
            <IconBriefcase className="size-3.5" stroke={1.75} />
            项目台账
          </TabsTrigger>
          <TabsTrigger value="board">
            <IconChecklist className="size-3.5" stroke={1.75} />
            拖拽任务板
          </TabsTrigger>
          <TabsTrigger value="templates">
            <IconTemplate className="size-3.5" stroke={1.75} />
            项目模板库
          </TabsTrigger>
        </TabsList>

        {/* Tab 1: 项目台账 */}
        <TabsContent value="projects" className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-3">
          {featuredProject ? (
            <ProjectFlow
              projectName={featuredProject.projectName}
              clientName={featuredProject.customerName || featuredProject.deptName || '企业交付项目'}
              statusLabel={getStatusMeta(featuredProject.status, PROJECT_STATUS_META).label}
              progressPercent={
                flowWorkspace?.tasks?.length
                  ? Math.round(
                      (flowWorkspace.tasks.filter((t) => t.status === 'DONE' || t.status === 'COMPLETED').length /
                        flowWorkspace.tasks.length) *
                        100,
                    )
                  : featuredProject.status === 'COMPLETED'
                    ? 100
                    : Number(featuredProject.progress ?? 0)
              }
              noteText={featuredProject.description || '点击打开项目空间查看成本毛利、WBS 任务与工时汇总'}
              budgetText={featuredProject.budgetAmount ? formatMoney(featuredProject.budgetAmount) : undefined}
              subtasks={(flowWorkspace?.tasks ?? []).map((t) => ({
                id: String(t.taskId),
                title: t.taskTitle || t.subject || `任务 #${t.taskId}`,
                statusLabel: getStatusMeta(t.status, PROJECT_STATUS_META).label,
                done: t.status === 'DONE' || t.status === 'COMPLETED',
                assignee: t.assigneeName || undefined,
              }))}
              roles={(flowWorkspace?.members ?? []).slice(0, 4).map((m) => ({
                name: pickStr(m as Record<string, unknown>, ['userName', 'memberName', 'nickName', 'name']),
                role: pickStr(m as Record<string, unknown>, ['roleName', 'projectRole', 'role'], '成员'),
              }))}
              onOpenProject={() => {
                setDrawerProjectId(featuredProject.projectId);
                setDrawerTab('overview');
              }}
            />
          ) : null}
          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={keyword}
                  onChange={(e) => {
                    setKeyword(e.target.value);
                    setPageNum(1);
                  }}
                  placeholder="搜索项目名称 / 编号 / 客户"
                  className="pl-8"
                />
              </div>
              <div className="w-36">
                <Select
                  value={statusFilter || '__ALL__'}
                  onValueChange={(v) => {
                    const next = String(v ?? '');
                    setStatusFilter(next === '__ALL__' ? '' : next);
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {statusFilter
                        ? getStatusMeta(statusFilter, PROJECT_STATUS_META).label
                        : '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部状态</SelectItem>
                    <SelectItem value="PLANNING">规划中</SelectItem>
                    <SelectItem value="IN_PROGRESS">进行中</SelectItem>
                    <SelectItem value="ON_HOLD">已暂停</SelectItem>
                    <SelectItem value="COMPLETED">已结项</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="text-xs text-muted-foreground">
              点击项目行打开项目空间抽屉（成本毛利 / WBS任务 / 团队）
            </div>
          </div>

          <DataTablePro
            className="min-h-[360px] flex-1"
            columns={projectColumns}
            data={projectsQuery.data?.items ?? []}
            rowKey={(row) => row.projectId}
            loading={projectsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={projectsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            activeRowKey={drawerProjectId}
            onRowClick={(row) => {
              setDrawerProjectId(row.projectId);
              setDrawerTab('overview');
            }}
            emptyTitle="暂无项目数据"
            emptyDescription="点击右上角新建项目，开启交付与成本毛利跟踪"
          />
        </TabsContent>

        {/* Tab 2: 1:1 affectui TaskBoard 拖拽看板（移动端自动切为状态筛选 + 卡片流） */}
        <TabsContent value="board" className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-3">
          {isMobile ? (
            <div data-slot="project-board-mobile" className="space-y-3">
              <div className="rounded-[10px] border border-border bg-muted/30 px-3 py-2 text-[11px] text-muted-foreground">
                手机端采用状态分组列表展示；复杂拖拽排期与甘特依赖调整建议在电脑端使用。
              </div>
              <div className="flex gap-1.5 overflow-x-auto pb-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
                {[
                  { id: 'ALL', label: `全部 (${projectBoardCards.length})` },
                  ...projectBoardStatuses.map((s) => ({
                    id: s.id,
                    label: `${s.label} (${projectBoardCards.filter((c) => c.status === s.id).length})`,
                  })),
                ].map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setMobileBoardStatus(opt.id)}
                    className={`min-h-9 shrink-0 cursor-pointer rounded-full border px-3 text-xs font-medium ${
                      mobileBoardStatus === opt.id
                        ? 'border-[var(--aui-primary)] bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                        : 'border-border bg-card text-foreground'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
              <div className="space-y-2.5">
                {projectBoardCards
                  .filter((c) => mobileBoardStatus === 'ALL' || c.status === mobileBoardStatus)
                  .map((card) => {
                    const p = card.payload as ProjectVO | undefined;
                    return (
                      <MobileListCard
                        key={card.id}
                        title={card.title}
                        subtitle={card.subText}
                        badge={<Badge tone="info">{projectBoardStatuses.find((s) => s.id === card.status)?.label || card.status}</Badge>}
                        fields={[
                          { key: 'code', label: '项目编号', value: card.key || '-' },
                          { key: 'assignee', label: '负责人', value: card.assignee || '未指派' },
                          { key: 'meta', label: '进度/预算', value: card.metaText || '-' },
                        ]}
                        onClick={() => {
                          if (p) {
                            setDrawerProjectId(p.projectId);
                            setDrawerTab('overview');
                          }
                        }}
                      />
                    );
                  })}
              </div>
            </div>
          ) : (
            <TaskBoard
              path={['协同办公 OA', '项目交付', '进度看板']}
              statuses={projectBoardStatuses}
              labels={projectBoardLabels}
              tasks={projectBoardCards}
              primaryActionLabel="进入项目空间"
              onMoveStatus={(card, nextStatus) => {
                const p = card.payload as ProjectVO | undefined;
                if (p) moveProjectStatusMutation.mutate({ project: p, nextStatus });
              }}
              onQuickAdd={(statusId, title) => quickAddProjectMutation.mutate({ statusId, title })}
              onCardAction={(card, action) => {
                const p = card.payload as ProjectVO | undefined;
                if (!p) return;
                if (action === 'edit') openEditProject(p);
                else {
                  setDrawerProjectId(p.projectId);
                  setDrawerTab('overview');
                }
              }}
            />
          )}
        </TabsContent>

        {/* Tab 2: 项目模板库 */}
        <TabsContent value="templates" className="flex min-h-0 flex-1 flex-col gap-3 p-3">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={templateColumns}
            data={templatesQuery.data?.items ?? []}
            rowKey={(row, idx) => row.templateId ?? row.id ?? idx}
            loading={templatesQuery.isLoading}
            pageNum={templatePageNum}
            pageSize={20}
            total={templatesQuery.data?.total ?? 0}
            onPageChange={setTemplatePageNum}
            emptyTitle="暂无项目模板"
            emptyDescription="沉淀标准 WBS 里程碑模板以便快速复制立项"
          />
        </TabsContent>
      </Tabs>

      {/* 项目工作空间只读详情抽屉（WBS 任务支持增删改） */}
      <DetailDrawer
        open={drawerProjectId !== null}
        onOpenChange={(open) => {
          if (!open) setDrawerProjectId(null);
        }}
        approvalInstanceId={(wsProject as { instanceId?: string } | undefined)?.instanceId}
        onApprovalActionCompleted={() => void workspaceQuery.refetch()}
        title={wsProject?.projectName || '项目空间'}
        description={
          wsProject
            ? `${wsProject.projectCode || `PRJ-${wsProject.projectId}`} · ${wsProject.customerName || wsProject.deptName || '内部项目'}`
            : '正在加载项目空间聚合数据...'
        }
        size="xl"
        headerExtra={
          wsProject ? (
            <Badge tone={mapTone(getStatusMeta(wsProject.status, PROJECT_STATUS_META).tone)} dot>
              {getStatusMeta(wsProject.status, PROJECT_STATUS_META).label}
            </Badge>
          ) : null
        }
      >
        {workspaceQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载项目空间...</div>
        ) : wsProject ? (
          <Tabs value={drawerTab} onValueChange={(v) => setDrawerTab(String(v))}>
            <TabsList variant="tray">
              <TabsTrigger value="overview">
                <IconChartBar className="size-3.5" stroke={1.75} />
                概览与成本毛利
              </TabsTrigger>
              <TabsTrigger value="tasks">
                <IconChecklist className="size-3.5" stroke={1.75} />
                WBS 任务 ({workspace?.tasks?.length ?? 0})
              </TabsTrigger>
              <TabsTrigger value="members">
                <IconUsers className="size-3.5" stroke={1.75} />
                团队成员 ({workspace?.members?.length ?? 0})
              </TabsTrigger>
            </TabsList>

            {/* 子 Tab 1: 概览与成本毛利（只读） */}
            <TabsContent value="overview" className="space-y-4 pt-3">
              <div className="grid grid-cols-4 gap-2.5">
                <Card>
                  <CardContent className="p-3">
                    <div className="text-[11px] text-muted-foreground">项目预算</div>
                    <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                      {formatMoney(wsProject.budgetAmount)}
                    </div>
                  </CardContent>
                </Card>
                <Card>
                  <CardContent className="p-3">
                    <div className="text-[11px] text-muted-foreground">实际总成本</div>
                    <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                      {formatMoney(wsProject.actualCostAmount)}
                    </div>
                  </CardContent>
                </Card>
                <Card>
                  <CardContent className="p-3">
                    <div className="text-[11px] text-muted-foreground">人工工时成本</div>
                    <div className="mt-1 text-base font-semibold tabular-nums text-foreground">
                      {formatMoney(wsProject.laborCostAmount)}
                    </div>
                  </CardContent>
                </Card>
                <Card>
                  <CardContent className="p-3">
                    <div className="text-[11px] text-muted-foreground">毛利 / 毛利率</div>
                    <div className="mt-1 text-base font-semibold tabular-nums text-primary">
                      {formatMoney(wsProject.grossMargin)}
                      <span className="ml-1 text-xs font-normal text-muted-foreground">
                        ({formatPercent(wsProject.grossMarginRate)})
                      </span>
                    </div>
                  </CardContent>
                </Card>
              </div>

              <Card>
                <CardHeader>
                  <CardTitle>项目基础档案（只读）</CardTitle>
                </CardHeader>
                <CardContent className="grid grid-cols-2 gap-3 text-xs">
                  <div>
                    <span className="text-muted-foreground">项目类型：</span>
                    <span className="font-medium text-foreground">
                      {PROJECT_TYPE_LABELS[wsProject.projectType || ''] ?? wsProject.projectType ?? '-'}
                    </span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">项目经理：</span>
                    <span className="font-medium text-foreground">{wsProject.managerName || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">归属部门：</span>
                    <span className="font-medium text-foreground">{wsProject.deptName || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">关联客户：</span>
                    <span className="font-medium text-foreground">{wsProject.customerName || '-'}</span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">计划周期：</span>
                    <span className="tabular-nums text-foreground">
                      {wsProject.startDate || '-'} 至 {wsProject.endDate || '-'}
                    </span>
                  </div>
                  <div>
                    <span className="text-muted-foreground">当前进度：</span>
                    <span className="font-semibold tabular-nums text-primary">{wsProject.progress ?? 0}%</span>
                  </div>
                  <div className="col-span-2">
                    <span className="text-muted-foreground">项目描述：</span>
                    <span className="text-foreground">{wsProject.description || '-'}</span>
                  </div>
                </CardContent>
              </Card>

              {workspace?.costSummary && Object.keys(workspace.costSummary).length > 0 ? (
                <Card>
                  <CardHeader>
                    <CardTitle>成本构成与 KPI 指标</CardTitle>
                  </CardHeader>
                  <CardContent className="grid grid-cols-3 gap-2.5 text-xs">
                    {Object.entries(workspace.costSummary)
                      .filter(([k]) => k !== 'projectId')
                      .map(([k, v]) => (
                        <div key={k} className="rounded-[6px] border border-border bg-muted/30 p-2.5">
                          <div className="truncate text-[11px] text-muted-foreground">
                            {COST_SUMMARY_LABELS[k] ?? k}
                          </div>
                          <div className="mt-0.5 font-semibold tabular-nums text-foreground">
                            {v !== null && v !== undefined && !Number.isNaN(Number(v))
                              ? formatMoney(Number(v))
                              : v !== null && v !== undefined
                                ? String(v)
                                : '-'}
                          </div>
                        </div>
                      ))}
                  </CardContent>
                </Card>
              ) : null}
            </TabsContent>

            {/* 子 Tab 2: WBS 任务 */}
            <TabsContent value="tasks" className="space-y-3 pt-3">
              <div className="flex items-center justify-between">
                <span className="text-xs text-muted-foreground">
                  管理当前项目下的 WBS 任务拆解、负责人与预估工时
                </span>
                <Button type="button" size="xs" onClick={openCreateTask}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建 WBS 任务
                </Button>
              </div>
              <DataTablePro
                columns={taskColumns}
                data={workspace?.tasks ?? []}
                rowKey={(row) => row.taskId}
                emptyTitle="暂无 WBS 任务"
                emptyDescription="点击右上角新建 WBS 任务开始排期"
              />
            </TabsContent>

            {/* 子 Tab 3: 团队成员 */}
            <TabsContent value="members" className="pt-3">
              <DataTablePro
                columns={memberColumns}
                data={workspace?.members ?? []}
                rowKey={(_, idx) => idx}
                emptyTitle="暂无团队成员"
                emptyDescription="当前项目尚未分配成员角色"
              />
            </TabsContent>
          </Tabs>
        ) : (
          <div className="py-12 text-center text-xs text-muted-foreground">未获取到项目空间数据</div>
        )}
      </DetailDrawer>

      {/* 新建 / 编辑项目 Dialog */}
      <Dialog open={projectDialogOpen} onOpenChange={setProjectDialogOpen}>
        <DialogContent className="w-[580px]">
          <DialogHeader>
            <DialogTitle>{projectForm.projectId ? '编辑项目' : '新建项目'}</DialogTitle>
            <DialogDescription>填写项目周期、预算金额与负责人，支持后续立项审批与工时归集。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">项目名称 *</label>
              <Input
                value={projectForm.projectName}
                onChange={(e) => setProjectForm((p) => ({ ...p, projectName: e.target.value }))}
                placeholder="输入项目名称"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">项目编号</label>
              <Input
                value={projectForm.projectCode}
                onChange={(e) => setProjectForm((p) => ({ ...p, projectCode: e.target.value }))}
                placeholder="留空自动生成"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">项目类型</label>
              <Select
                value={projectForm.projectType}
                onValueChange={(v) => setProjectForm((p) => ({ ...p, projectType: String(v ?? 'DELIVERY') }))}
              >
                <SelectTrigger>
                  <SelectValue>{PROJECT_TYPE_LABELS[projectForm.projectType] ?? projectForm.projectType}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="DELIVERY">客户交付</SelectItem>
                  <SelectItem value="INTERNAL">内部研发</SelectItem>
                  <SelectItem value="CONSULTING">咨询实施</SelectItem>
                  <SelectItem value="OPERATION">运维托管</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">项目经理</label>
              <Input
                value={projectForm.managerName}
                onChange={(e) => setProjectForm((p) => ({ ...p, managerName: e.target.value }))}
                placeholder="负责人姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">所属部门</label>
              <Input
                value={projectForm.deptName}
                onChange={(e) => setProjectForm((p) => ({ ...p, deptName: e.target.value }))}
                placeholder="部门名称"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">关联客户</label>
              <Input
                value={projectForm.customerName}
                onChange={(e) => setProjectForm((p) => ({ ...p, customerName: e.target.value }))}
                placeholder="选填"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">项目预算（元）</label>
              <Input
                type="number"
                step="0.01"
                value={projectForm.budgetAmount}
                onChange={(e) => setProjectForm((p) => ({ ...p, budgetAmount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">开始日期</label>
              <Input
                type="date"
                value={projectForm.startDate}
                onChange={(e) => setProjectForm((p) => ({ ...p, startDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">结束日期</label>
              <Input
                type="date"
                value={projectForm.endDate}
                onChange={(e) => setProjectForm((p) => ({ ...p, endDate: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">项目描述</label>
              <Textarea
                value={projectForm.description}
                onChange={(e) => setProjectForm((p) => ({ ...p, description: e.target.value }))}
                placeholder="填写交付目标与范围说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setProjectDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!projectForm.projectName.trim() || saveProjectMutation.isPending}
              onClick={() => saveProjectMutation.mutate(projectForm)}
            >
              {saveProjectMutation.isPending ? '保存中...' : '保存项目'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑 WBS 任务 Dialog */}
      <Dialog open={taskDialogOpen} onOpenChange={setTaskDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>{taskForm.taskId ? '编辑 WBS 任务' : '新建 WBS 任务'}</DialogTitle>
            <DialogDescription>维护当前项目下的 WBS 分解任务及工时预算。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">任务标题 *</label>
              <Input
                value={taskForm.taskTitle}
                onChange={(e) => setTaskForm((p) => ({ ...p, taskTitle: e.target.value }))}
                placeholder="如：接口联调与验收测试"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">负责人</label>
              <Input
                value={taskForm.assigneeName}
                onChange={(e) => setTaskForm((p) => ({ ...p, assigneeName: e.target.value }))}
                placeholder="成员姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">优先级</label>
              <Select
                value={taskForm.priority}
                onValueChange={(v) => setTaskForm((p) => ({ ...p, priority: String(v ?? 'MEDIUM') }))}
              >
                <SelectTrigger>
                  <SelectValue>{PRIORITY_META[taskForm.priority]?.label ?? taskForm.priority}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="URGENT">紧急</SelectItem>
                  <SelectItem value="HIGH">高</SelectItem>
                  <SelectItem value="MEDIUM">中</SelectItem>
                  <SelectItem value="LOW">低</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">任务状态</label>
              <Select
                value={taskForm.status}
                onValueChange={(v) => setTaskForm((p) => ({ ...p, status: String(v ?? 'TODO') }))}
              >
                <SelectTrigger>
                  <SelectValue>{getStatusMeta(taskForm.status, PROJECT_STATUS_META).label}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="NOT_STARTED">未开始</SelectItem>
                  <SelectItem value="TODO">待开始</SelectItem>
                  <SelectItem value="IN_PROGRESS">进行中</SelectItem>
                  <SelectItem value="DOING">执行中</SelectItem>
                  <SelectItem value="COMPLETED">已完成</SelectItem>
                  <SelectItem value="DONE">已结项</SelectItem>
                  <SelectItem value="BLOCKED">已阻塞</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">进度（%）</label>
              <Input
                type="number"
                min={0}
                max={100}
                value={taskForm.progress}
                onChange={(e) => setTaskForm((p) => ({ ...p, progress: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">截止日期</label>
              <Input
                type="date"
                value={taskForm.dueDate}
                onChange={(e) => setTaskForm((p) => ({ ...p, dueDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">预估工时（小时）</label>
              <Input
                type="number"
                min={0}
                step="0.5"
                value={taskForm.estimatedHours}
                onChange={(e) => setTaskForm((p) => ({ ...p, estimatedHours: e.target.value }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setTaskDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!taskForm.taskTitle.trim() || saveTaskMutation.isPending}
              onClick={() => saveTaskMutation.mutate(taskForm)}
            >
              {saveTaskMutation.isPending ? '保存中...' : '保存任务'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建项目模板 Dialog */}
      <Dialog open={templateDialogOpen} onOpenChange={setTemplateDialogOpen}>
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>新建项目模板</DialogTitle>
            <DialogDescription>创建可复用的标准交付模板。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">模板名称 *</label>
              <Input
                value={templateForm.templateName}
                onChange={(e) => setTemplateForm((p) => ({ ...p, templateName: e.target.value }))}
                placeholder="如：SaaS 标准实施交付模板"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">适用项目类型</label>
              <Select
                value={templateForm.projectType}
                onValueChange={(v) => setTemplateForm((p) => ({ ...p, projectType: String(v ?? 'DELIVERY') }))}
              >
                <SelectTrigger>
                  <SelectValue>{PROJECT_TYPE_LABELS[templateForm.projectType] ?? templateForm.projectType}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="DELIVERY">客户交付</SelectItem>
                  <SelectItem value="INTERNAL">内部研发</SelectItem>
                  <SelectItem value="CONSULTING">咨询实施</SelectItem>
                  <SelectItem value="OPERATION">运维托管</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">模板说明</label>
              <Textarea
                value={templateForm.description}
                onChange={(e) => setTemplateForm((p) => ({ ...p, description: e.target.value }))}
                placeholder="说明适用场景及标准里程碑阶段"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setTemplateDialogOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!templateForm.templateName.trim() || createTemplateMutation.isPending}
              onClick={() => createTemplateMutation.mutate()}
            >
              {createTemplateMutation.isPending ? '保存中...' : '创建模板'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除项目确认 */}
      <Dialog
        open={deleteProjectTarget !== null}
        onOpenChange={(open) => {
          if (!open) setDeleteProjectTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>确认删除项目</DialogTitle>
            <DialogDescription>
              即将删除项目「{deleteProjectTarget?.projectName}」，删除后不可恢复。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setDeleteProjectTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={deleteProjectMutation.isPending}
              onClick={() => {
                if (deleteProjectTarget) deleteProjectMutation.mutate(deleteProjectTarget.projectId);
              }}
            >
              {deleteProjectMutation.isPending ? '删除中...' : '确认删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除任务确认 */}
      <Dialog
        open={deleteTaskTarget !== null}
        onOpenChange={(open) => {
          if (!open) setDeleteTaskTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>确认删除 WBS 任务</DialogTitle>
            <DialogDescription>
              即将删除任务「{deleteTaskTarget?.taskTitle}」，删除后不可恢复。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setDeleteTaskTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={deleteTaskMutation.isPending}
              onClick={() => {
                if (deleteTaskTarget) deleteTaskMutation.mutate(deleteTaskTarget.taskId);
              }}
            >
              {deleteTaskMutation.isPending ? '删除中...' : '确认删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
