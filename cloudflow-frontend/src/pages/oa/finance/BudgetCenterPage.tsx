import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAdjustments,
  IconChartBar,
  IconEdit,
  IconEye,
  IconListDetails,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconSettings,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type StatusMeta } from '@/services/oa/common';
import { OA_BIZ_TYPE_LABELS, labelOf } from '@/lib/enum-labels';
import {
  oaFinanceApi,
  type BudgetAdjustmentVO,
  type BudgetLedgerVO,
  type BudgetPlanVO,
  type BudgetSubjectVO,
} from '@/services/oa/finance';

const CURRENT_YEAR = new Date().getFullYear();

const FISCAL_YEAR_OPTIONS = [
  { value: 'ALL', label: '全部财年' },
  { value: String(CURRENT_YEAR - 1), label: `${CURRENT_YEAR - 1} 财年` },
  { value: String(CURRENT_YEAR), label: `${CURRENT_YEAR} 财年` },
  { value: String(CURRENT_YEAR + 1), label: `${CURRENT_YEAR + 1} 财年` },
] as const;

const PLAN_STATUS_OPTIONS = [
  { value: 'ALL', label: '全部状态' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'APPROVING', label: '审批中' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'ACTIVE', label: '生效中' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CLOSED', label: '已关闭' },
] as const;

const CONTROL_MODE_OPTIONS = [
  { value: 'STRONG', label: '刚性控制 (超额拦截)' },
  { value: 'SOFT', label: '柔性控制 (超额预警)' },
] as const;

const SUBJECT_CATEGORY_OPTIONS = [
  { value: 'EXPENSE', label: '费用类' },
  { value: 'COST', label: '成本类' },
  { value: 'CAPEX', label: '资本性支出' },
  { value: 'PROJECT', label: '项目专项' },
  { value: 'OTHER', label: '其他' },
] as const;

const ADJUST_TYPE_OPTIONS = [
  { value: 'INCREASE', label: '预算追加' },
  { value: 'ADD', label: '预算追加' },
  { value: 'DECREASE', label: '预算核减' },
  { value: 'REDUCE', label: '预算核减' },
  { value: 'TRANSFER', label: '预算调剂' },
] as const;

const ENABLE_STATUS_OPTIONS = [
  { value: 'ACTIVE', label: '启用' },
  { value: 'INACTIVE', label: '停用' },
] as const;

const BUDGET_STATUS_FALLBACK: Record<string, StatusMeta> = {
  INACTIVE: { label: '停用', tone: 'neutral' },
  RESERVE: { label: '预占', tone: 'warning' },
  DEDUCT: { label: '扣减', tone: 'danger' },
  WRITEOFF: { label: '核销扣减', tone: 'danger' },
  RELEASE: { label: '释放', tone: 'success' },
  ADJUST: { label: '调整', tone: 'info' },
};

function toBadgeTone(tone?: string): BadgeTone {
  if (tone === 'brand') return 'purple';
  if (
    tone === 'neutral'
    || tone === 'info'
    || tone === 'success'
    || tone === 'warning'
    || tone === 'danger'
    || tone === 'purple'
  ) {
    return tone;
  }
  return 'neutral';
}

function getOptionLabel(
  options: ReadonlyArray<{ value: string; label: string }>,
  value?: string | null,
  fallback = '-',
): string {
  if (!value) return fallback;
  return options.find((item) => item.value === value)?.label ?? value;
}

function computeUsageRate(plan: BudgetPlanVO): number {
  if (typeof plan.usageRate === 'number' && !Number.isNaN(plan.usageRate)) {
    return Math.max(0, Math.min(100, Number(plan.usageRate.toFixed(1))));
  }
  const total = Number(plan.budgetAmount ?? 0);
  if (total <= 0) return 0;
  const used = Number(plan.usedAmount ?? 0) + Number(plan.reservedAmount ?? 0);
  return Math.max(0, Math.min(100, Number(((used / total) * 100).toFixed(1))));
}

function UsageProgressBar({ rate, compact = false }: { rate: number; compact?: boolean }) {
  const safeRate = Math.max(0, Math.min(100, rate));
  const barToneClass =
    safeRate >= 95
      ? 'bg-[var(--error)]'
      : safeRate >= 80
        ? 'bg-[var(--warning)]'
        : 'bg-primary';
  return (
    <div className={cn('flex items-center gap-2', compact ? 'w-32' : 'w-full')}>
      <div className={cn('flex-1 overflow-hidden rounded-full bg-muted', compact ? 'h-1.5' : 'h-2')}>
        <div
          className={cn('h-full rounded-full transition-all', barToneClass)}
          style={{ width: `${safeRate}%` }}
        />
      </div>
      <span
        className={cn(
          'shrink-0 text-xs font-medium tabular-nums',
          safeRate >= 95
            ? 'text-[var(--error)]'
            : safeRate >= 80
              ? 'text-[var(--warning)]'
              : 'text-foreground',
        )}
      >
        {safeRate.toFixed(1)}%
      </span>
    </div>
  );
}

interface PlanFormState {
  planId?: number;
  planName: string;
  fiscalYear: string;
  deptName: string;
  subjectId: string;
  budgetAmount: string;
  controlMode: string;
}

const EMPTY_PLAN_FORM: PlanFormState = {
  planName: '',
  fiscalYear: String(CURRENT_YEAR),
  deptName: '',
  subjectId: '',
  budgetAmount: '',
  controlMode: 'STRONG',
};

interface SubjectFormState {
  subjectId?: number;
  subjectCode: string;
  subjectName: string;
  category: string;
  status: string;
  remark: string;
}

const EMPTY_SUBJECT_FORM: SubjectFormState = {
  subjectCode: '',
  subjectName: '',
  category: 'EXPENSE',
  status: 'ACTIVE',
  remark: '',
};

interface AdjustmentFormState {
  planId: string;
  adjustType: string;
  adjustAmount: string;
  reason: string;
}

const EMPTY_ADJUSTMENT_FORM: AdjustmentFormState = {
  planId: '',
  adjustType: 'INCREASE',
  adjustAmount: '',
  reason: '',
};

export default function BudgetCenterPage() {
  const queryClient = useQueryClient();
  const [tab, setTab] = React.useState('plans');

  // Filters
  const [fiscalYear, setFiscalYear] = React.useState(String(CURRENT_YEAR));
  const [planStatus, setPlanStatus] = React.useState('ALL');
  const [planKeyword, setPlanKeyword] = React.useState('');
  const [planPage, setPlanPage] = React.useState(1);
  const [planPageSize, setPlanPageSize] = React.useState(20);

  const [subjectKeyword, setSubjectKeyword] = React.useState('');
  const [subjectPage, setSubjectPage] = React.useState(1);
  const [subjectPageSize, setSubjectPageSize] = React.useState(20);

  const [adjustStatus, setAdjustStatus] = React.useState('ALL');
  const [adjustPage, setAdjustPage] = React.useState(1);
  const [adjustPageSize, setAdjustPageSize] = React.useState(20);

  const [ledgerPlanFilter, setLedgerPlanFilter] = React.useState('ALL');
  const [ledgerPage, setLedgerPage] = React.useState(1);
  const [ledgerPageSize, setLedgerPageSize] = React.useState(20);

  // Drawer & Dialogs
  const [activePlan, setActivePlan] = React.useState<BudgetPlanVO | null>(null);
  const [planDialogOpen, setPlanDialogOpen] = React.useState(false);
  const [planForm, setPlanForm] = React.useState<PlanFormState>(EMPTY_PLAN_FORM);

  const [subjectDialogOpen, setSubjectDialogOpen] = React.useState(false);
  const [subjectForm, setSubjectForm] = React.useState<SubjectFormState>(EMPTY_SUBJECT_FORM);

  const [adjustDialogOpen, setAdjustDialogOpen] = React.useState(false);
  const [adjustForm, setAdjustForm] = React.useState<AdjustmentFormState>(EMPTY_ADJUSTMENT_FORM);

  // Queries
  const plansQuery = useQuery({
    queryKey: ['oa-budget-plans', fiscalYear, planStatus, planKeyword, planPage, planPageSize],
    queryFn: () =>
      oaFinanceApi.listBudgetPlans({
        pageNum: planPage,
        pageSize: planPageSize,
        fiscalYear: fiscalYear === 'ALL' ? undefined : Number(fiscalYear),
        status: planStatus === 'ALL' ? undefined : planStatus,
        planName: planKeyword.trim() || undefined,
      }),
  });

  const subjectsQuery = useQuery({
    queryKey: ['oa-budget-subjects', subjectKeyword, subjectPage, subjectPageSize],
    queryFn: () =>
      oaFinanceApi.listBudgetSubjects({
        pageNum: subjectPage,
        pageSize: subjectPageSize,
        subjectName: subjectKeyword.trim() || undefined,
      }),
  });

  const adjustmentsQuery = useQuery({
    queryKey: ['oa-budget-adjustments', adjustStatus, adjustPage, adjustPageSize],
    queryFn: () =>
      oaFinanceApi.listBudgetAdjustments({
        pageNum: adjustPage,
        pageSize: adjustPageSize,
        status: adjustStatus === 'ALL' ? undefined : adjustStatus,
      }),
    enabled: tab === 'adjustments',
  });

  const ledgersQuery = useQuery({
    queryKey: ['oa-budget-ledgers', ledgerPlanFilter, ledgerPage, ledgerPageSize],
    queryFn: () =>
      oaFinanceApi.listBudgetLedgers({
        pageNum: ledgerPage,
        pageSize: ledgerPageSize,
        planId: ledgerPlanFilter === 'ALL' ? undefined : Number(ledgerPlanFilter),
      }),
    enabled: tab === 'ledgers',
  });

  const drawerLedgersQuery = useQuery({
    queryKey: ['oa-budget-plan-drawer-ledgers', activePlan?.planId],
    queryFn: () =>
      oaFinanceApi.listBudgetLedgers({
        planId: activePlan?.planId,
        pageNum: 1,
        pageSize: 15,
      }),
    enabled: activePlan !== null,
  });

  const drawerAdjustmentsQuery = useQuery({
    queryKey: ['oa-budget-plan-drawer-adjustments', activePlan?.planId],
    queryFn: () =>
      oaFinanceApi.listBudgetAdjustments({
        planId: activePlan?.planId,
        pageNum: 1,
        pageSize: 10,
      }),
    enabled: activePlan !== null,
  });

  // Mutations
  const savePlanMutation = useMutation({
    mutationFn: (form: PlanFormState) => {
      const payload: Partial<BudgetPlanVO> = {
        planId: form.planId,
        planName: form.planName.trim(),
        fiscalYear: Number(form.fiscalYear),
        deptName: form.deptName.trim() || undefined,
        subjectId: form.subjectId ? Number(form.subjectId) : undefined,
        budgetAmount: Number(form.budgetAmount || 0),
        controlMode: form.controlMode,
      };
      if (form.planId) {
        return oaFinanceApi.updateBudgetPlan(payload);
      }
      return oaFinanceApi.createBudgetPlan(payload);
    },
    onSuccess: () => {
      toast.success(planForm.planId ? '预算计划已更新' : '预算计划已创建');
      setPlanDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-budget-plans'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存预算计划失败')),
  });

  const submitPlanMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.submitBudgetPlan(id),
    onSuccess: () => {
      toast.success('预算计划已提交审批');
      void queryClient.invalidateQueries({ queryKey: ['oa-budget-plans'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交审批失败')),
  });

  const saveSubjectMutation = useMutation({
    mutationFn: (form: SubjectFormState) => {
      const payload: Partial<BudgetSubjectVO> = {
        subjectId: form.subjectId,
        subjectCode: form.subjectCode.trim(),
        subjectName: form.subjectName.trim(),
        category: form.category,
        status: form.status,
        remark: form.remark.trim() || undefined,
      };
      if (form.subjectId) {
        return oaFinanceApi.updateBudgetSubject(payload);
      }
      return oaFinanceApi.createBudgetSubject(payload);
    },
    onSuccess: () => {
      toast.success(subjectForm.subjectId ? '预算科目已更新' : '预算科目已创建');
      setSubjectDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-budget-subjects'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存预算科目失败')),
  });

  const deleteSubjectMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.deleteBudgetSubject(id),
    onSuccess: () => {
      toast.success('预算科目已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-budget-subjects'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除预算科目失败')),
  });

  const createAdjustMutation = useMutation({
    mutationFn: (form: AdjustmentFormState) =>
      oaFinanceApi.createBudgetAdjustment({
        planId: Number(form.planId),
        adjustType: form.adjustType,
        adjustAmount: Number(form.adjustAmount),
        reason: form.reason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('预算调整单已创建');
      setAdjustDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-budget-adjustments'] });
      void queryClient.invalidateQueries({ queryKey: ['oa-budget-plans'] });
      if (activePlan) {
        void queryClient.invalidateQueries({
          queryKey: ['oa-budget-plan-drawer-adjustments', activePlan.planId],
        });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建预算调整失败')),
  });

  // Helpers
  const planItems = plansQuery.data?.items ?? [];
  const subjectItems = subjectsQuery.data?.items ?? [];

  const planSummary = React.useMemo(() => {
    const totalBudget = planItems.reduce((acc, item) => acc + Number(item.budgetAmount ?? 0), 0);
    const totalUsed = planItems.reduce((acc, item) => acc + Number(item.usedAmount ?? 0), 0);
    const totalReserved = planItems.reduce((acc, item) => acc + Number(item.reservedAmount ?? 0), 0);
    const totalAvailable = planItems.reduce(
      (acc, item) =>
        acc + Number(item.availableAmount ?? Math.max(0, Number(item.budgetAmount ?? 0) - Number(item.usedAmount ?? 0) - Number(item.reservedAmount ?? 0))),
      0,
    );
    const overallRate =
      totalBudget > 0 ? Math.min(100, Number((((totalUsed + totalReserved) / totalBudget) * 100).toFixed(1))) : 0;
    return { totalBudget, totalUsed, totalReserved, totalAvailable, overallRate };
  }, [planItems]);

  const openCreatePlan = () => {
    setPlanForm({
      ...EMPTY_PLAN_FORM,
      fiscalYear: fiscalYear === 'ALL' ? String(CURRENT_YEAR) : fiscalYear,
      subjectId: subjectItems[0] ? String(subjectItems[0].subjectId) : '',
    });
    setPlanDialogOpen(true);
  };

  const openEditPlan = (row: BudgetPlanVO) => {
    setPlanForm({
      planId: row.planId,
      planName: row.planName ?? '',
      fiscalYear: String(row.fiscalYear ?? CURRENT_YEAR),
      deptName: row.deptName ?? '',
      subjectId: row.subjectId ? String(row.subjectId) : '',
      budgetAmount: row.budgetAmount !== undefined ? String(row.budgetAmount) : '',
      controlMode: row.controlMode ?? 'STRONG',
    });
    setPlanDialogOpen(true);
  };

  const openCreateSubject = () => {
    setSubjectForm(EMPTY_SUBJECT_FORM);
    setSubjectDialogOpen(true);
  };

  const openEditSubject = (row: BudgetSubjectVO) => {
    setSubjectForm({
      subjectId: row.subjectId,
      subjectCode: row.subjectCode ?? '',
      subjectName: row.subjectName ?? '',
      category: row.category ?? 'EXPENSE',
      status: row.status ?? 'ACTIVE',
      remark: row.remark ?? '',
    });
    setSubjectDialogOpen(true);
  };

  const openCreateAdjustment = (preselectPlanId?: number) => {
    setAdjustForm({
      ...EMPTY_ADJUSTMENT_FORM,
      planId: preselectPlanId
        ? String(preselectPlanId)
        : planItems[0]
          ? String(planItems[0].planId)
          : '',
    });
    setAdjustDialogOpen(true);
  };

  // Columns
  const planColumns: DataTableColumn<BudgetPlanVO>[] = [
    {
      key: 'planName',
      title: '预算计划 / 编号',
      width: 220,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.planName}</div>
          <div className="truncate text-[11px] text-muted-foreground tabular-nums">
            {row.planNo || (row.planId ?? (row as { id?: number }).id ? `BP-${row.planId ?? (row as { id?: number }).id}` : '-')}
          </div>
        </div>
      ),
    },
    {
      key: 'fiscalYear',
      title: '财年',
      width: 75,
      render: (row) => <span className="tabular-nums text-foreground">{row.fiscalYear || '-'}</span>,
    },
    {
      key: 'deptSubject',
      title: '部门 / 科目',
      width: 170,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.deptName || '-'}</div>
          <div className="truncate text-[11px] text-muted-foreground">{row.subjectName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'budgetAmount',
      title: '预算总额',
      align: 'right',
      width: 120,
      render: (row) => (
        <span className="font-medium text-foreground tabular-nums">
          {formatMoney(row.budgetAmount)}
        </span>
      ),
    },
    {
      key: 'usedAmount',
      title: '已用 / 预占',
      align: 'right',
      width: 140,
      render: (row) => (
        <div className="tabular-nums">
          <div className="text-foreground">{formatMoney(row.usedAmount)}</div>
          <div className="text-[11px] text-muted-foreground">预占 {formatMoney(row.reservedAmount)}</div>
        </div>
      ),
    },
    {
      key: 'availableAmount',
      title: '可用余额',
      align: 'right',
      width: 120,
      render: (row) => {
        const avail =
          row.availableAmount
          ?? Math.max(0, Number(row.budgetAmount ?? 0) - Number(row.usedAmount ?? 0) - Number(row.reservedAmount ?? 0));
        return (
          <span className="font-medium text-[var(--success)] tabular-nums">
            {formatMoney(avail)}
          </span>
        );
      },
    },
    {
      key: 'usageRate',
      title: '执行进度',
      width: 150,
      render: (row) => <UsageProgressBar rate={computeUsageRate(row)} compact />,
    },
    {
      key: 'controlMode',
      title: '控制模式',
      width: 95,
      render: (row) => (
        <Badge tone={(row.controlMode || '').toUpperCase() === 'STRONG' ? 'danger' : 'warning'}>
          {(row.controlMode || '').toUpperCase() === 'STRONG' ? '刚性控制' : '柔性预警'}
        </Badge>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 88,
      render: (row) => {
        const meta = getStatusMeta(row.status, BUDGET_STATUS_FALLBACK);
        return (
          <Badge tone={toBadgeTone(meta.tone)} dot>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 195,
      render: (row) => {
        const st = (row.status || '').toUpperCase();
        const isEditable = st === 'DRAFT' || st === 'REJECTED' || st === '';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(event) => event.stopPropagation()}
          >
            <Button size="xs" variant="ghost" onClick={() => setActivePlan(row)}>
              <IconEye className="size-3.5" stroke={1.75} />
              概览
            </Button>
            {isEditable ? (
              <>
                <Button size="xs" variant="ghost" onClick={() => openEditPlan(row)}>
                  <IconEdit className="size-3.5" stroke={1.75} />
                </Button>
                <Button
                  size="xs"
                  variant="outline"
                  disabled={submitPlanMutation.isPending}
                  onClick={() => submitPlanMutation.mutate(row.planId)}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交
                </Button>
              </>
            ) : (
              <Button size="xs" variant="outline" onClick={() => openCreateAdjustment(row.planId)}>
                <IconAdjustments className="size-3.5" stroke={1.75} />
                调整
              </Button>
            )}
          </div>
        );
      },
    },
  ];

  const subjectColumns: DataTableColumn<BudgetSubjectVO>[] = [
    {
      key: 'subjectCode',
      title: '科目编码',
      width: 140,
      render: (row) => <span className="font-mono text-xs text-muted-foreground">{row.subjectCode}</span>,
    },
    {
      key: 'subjectName',
      title: '科目名称',
      width: 220,
      render: (row) => <span className="font-medium text-foreground">{row.subjectName}</span>,
    },
    {
      key: 'category',
      title: '科目分类',
      width: 120,
      render: (row) => (
        <Badge tone="info">{getOptionLabel(SUBJECT_CATEGORY_OPTIONS, row.category)}</Badge>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, BUDGET_STATUS_FALLBACK);
        return (
          <Badge tone={toBadgeTone(meta.tone)} dot>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'remark',
      title: '备注',
      render: (row) => (
        <span className="block max-w-[300px] truncate text-xs text-muted-foreground">
          {row.remark || '-'}
        </span>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 130,
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="ghost" onClick={() => openEditSubject(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
            编辑
          </Button>
          <Button
            size="xs"
            variant="ghost"
            disabled={deleteSubjectMutation.isPending}
            onClick={() => deleteSubjectMutation.mutate(row.subjectId)}
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const adjustmentColumns: DataTableColumn<BudgetAdjustmentVO>[] = [
    {
      key: 'adjustmentId',
      title: '调整单号',
      width: 100,
      render: (row) => (
        <span className="font-mono text-xs text-muted-foreground">ADJ-{row.adjustmentId}</span>
      ),
    },
    {
      key: 'planName',
      title: '关联预算计划',
      width: 220,
      render: (row) => (
        <span className="font-medium text-foreground">
          {row.planName || `计划 #${row.planId}`}
        </span>
      ),
    },
    {
      key: 'adjustType',
      title: '调整类型',
      width: 110,
      render: (row) => {
        const upper = (row.adjustType || '').toUpperCase();
        return (
          <Badge tone={upper === 'INCREASE' ? 'success' : upper === 'DECREASE' ? 'danger' : 'info'}>
            {getOptionLabel(ADJUST_TYPE_OPTIONS, row.adjustType)}
          </Badge>
        );
      },
    },
    {
      key: 'adjustAmount',
      title: '调整金额',
      align: 'right',
      width: 130,
      render: (row) => (
        <span className="font-medium text-foreground tabular-nums">
          {formatMoney(row.adjustAmount)}
        </span>
      ),
    },
    {
      key: 'reason',
      title: '调整原因',
      render: (row) => (
        <span className="block max-w-[280px] truncate text-xs text-muted-foreground">
          {row.reason || '-'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, BUDGET_STATUS_FALLBACK);
        return (
          <Badge tone={toBadgeTone(meta.tone)} dot>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'createTime',
      title: '创建时间',
      width: 155,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">{row.createTime || '-'}</span>
      ),
    },
  ];

  const ledgerColumns: DataTableColumn<BudgetLedgerVO>[] = [
    {
      key: 'ledgerId',
      title: '流水ID',
      width: 90,
      render: (row) => (
        <span className="font-mono text-xs text-muted-foreground">#{row.ledgerId}</span>
      ),
    },
    {
      key: 'planId',
      title: '预算计划ID',
      width: 110,
      render: (row) => <span className="tabular-nums text-foreground">{row.planId ? `BP-${row.planId}` : '-'}</span>,
    },
    {
      key: 'bizNo',
      title: '业务单据',
      width: 180,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.bizNo || '-'}</div>
          <div className="truncate text-[11px] text-muted-foreground">{labelOf(row.bizType, OA_BIZ_TYPE_LABELS, '-')}</div>
        </div>
      ),
    },
    {
      key: 'actionType',
      title: '变动动作',
      width: 95,
      render: (row) => {
        const meta = getStatusMeta(row.actionType, BUDGET_STATUS_FALLBACK);
        return <Badge tone={toBadgeTone(meta.tone)}>{meta.label}</Badge>;
      },
    },
    {
      key: 'amount',
      title: '变动金额',
      align: 'right',
      width: 125,
      render: (row) => (
        <span className="font-medium text-foreground tabular-nums">{formatMoney(row.amount)}</span>
      ),
    },
    {
      key: 'balanceAfter',
      title: '变更后余额',
      align: 'right',
      width: 125,
      render: (row) => (
        <span className="text-muted-foreground tabular-nums">{formatMoney(row.balanceAfter)}</span>
      ),
    },
    {
      key: 'remark',
      title: '摘要',
      render: (row) => (
        <span className="block max-w-[240px] truncate text-xs text-muted-foreground">
          {row.remark || '-'}
        </span>
      ),
    },
    {
      key: 'createTime',
      title: '发生时间',
      width: 155,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">{row.createTime || '-'}</span>
      ),
    },
  ];

  const handleRefresh = () => {
    if (tab === 'plans') void plansQuery.refetch();
    else if (tab === 'subjects') void subjectsQuery.refetch();
    else if (tab === 'adjustments') void adjustmentsQuery.refetch();
    else void ledgersQuery.refetch();
  };

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="预算管理中心"
        badge={<Badge tone="info">OA 财务</Badge>}
        actions={
          <>
            <Button size="sm" variant="outline" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {tab === 'plans' ? (
              <Button size="sm" onClick={openCreatePlan}>
                <IconPlus className="size-3.5" stroke={2} />
                新建预算计划
              </Button>
            ) : tab === 'subjects' ? (
              <Button size="sm" onClick={openCreateSubject}>
                <IconPlus className="size-3.5" stroke={2} />
                新建预算科目
              </Button>
            ) : tab === 'adjustments' ? (
              <Button size="sm" onClick={() => openCreateAdjustment()}>
                <IconPlus className="size-3.5" stroke={2} />
                发起预算调整
              </Button>
            ) : null}
          </>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => setTab(String(v))}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="plans">
            <IconChartBar className="size-3.5" stroke={1.75} />
            预算编制计划
          </TabsTrigger>
          <TabsTrigger value="subjects">
            <IconSettings className="size-3.5" stroke={1.75} />
            预算科目
          </TabsTrigger>
          <TabsTrigger value="adjustments">
            <IconAdjustments className="size-3.5" stroke={1.75} />
            预算调整
          </TabsTrigger>
          <TabsTrigger value="ledgers">
            <IconListDetails className="size-3.5" stroke={1.75} />
            执行台账
          </TabsTrigger>
        </TabsList>

        {/* Tab 1: 预算编制计划 */}
        <TabsContent value="plans" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Card>
              <CardContent className="py-2.5">
                <div className="text-[11px] text-muted-foreground">本页预算总额</div>
                <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                  {formatMoney(planSummary.totalBudget)}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="py-2.5">
                <div className="text-[11px] text-muted-foreground">已使用 / 预占</div>
                <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                  {formatMoney(planSummary.totalUsed)}
                </div>
                <div className="text-[11px] text-muted-foreground tabular-nums">
                  预占 {formatMoney(planSummary.totalReserved)}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="py-2.5">
                <div className="text-[11px] text-muted-foreground">可用余额</div>
                <div className="mt-0.5 text-lg font-semibold text-[var(--success)] tabular-nums">
                  {formatMoney(planSummary.totalAvailable)}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="flex flex-col justify-center gap-1.5 py-2.5">
                <div className="text-[11px] text-muted-foreground">总体执行率</div>
                <UsageProgressBar rate={planSummary.overallRate} />
              </CardContent>
            </Card>
          </div>

          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-60">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={planKeyword}
                onChange={(e) => {
                  setPlanKeyword(e.target.value);
                  setPlanPage(1);
                }}
                placeholder="搜索预算计划名称..."
                className="pl-8"
              />
            </div>

            <div className="w-36">
              <Select
                value={fiscalYear}
                onValueChange={(v) => {
                  setFiscalYear(String(v ?? 'ALL'));
                  setPlanPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(FISCAL_YEAR_OPTIONS, String(val ?? 'ALL'), '全部财年')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {FISCAL_YEAR_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="w-36">
              <Select
                value={planStatus}
                onValueChange={(v) => {
                  setPlanStatus(String(v ?? 'ALL'));
                  setPlanPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(PLAN_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {PLAN_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={planColumns}
            data={planItems}
            rowKey={(row) => row.planId}
            loading={plansQuery.isLoading}
            pageNum={planPage}
            pageSize={planPageSize}
            total={plansQuery.data?.total ?? 0}
            onPageChange={setPlanPage}
            onPageSizeChange={(size) => {
              setPlanPageSize(size);
              setPlanPage(1);
            }}
            onRowClick={(row) => setActivePlan(row)}
            activeRowKey={activePlan?.planId ?? null}
            emptyTitle="暂无预算编制计划"
            emptyDescription="切换财年筛选或点击「新建预算计划」开始编制"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 2: 预算科目 */}
        <TabsContent value="subjects" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-64">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={subjectKeyword}
                onChange={(e) => {
                  setSubjectKeyword(e.target.value);
                  setSubjectPage(1);
                }}
                placeholder="搜索预算科目名称或编码..."
                className="pl-8"
              />
            </div>
          </div>

          <DataTablePro
            columns={subjectColumns}
            data={subjectItems}
            rowKey={(row) => row.subjectId}
            loading={subjectsQuery.isLoading}
            pageNum={subjectPage}
            pageSize={subjectPageSize}
            total={subjectsQuery.data?.total ?? 0}
            onPageChange={setSubjectPage}
            onPageSizeChange={(size) => {
              setSubjectPageSize(size);
              setSubjectPage(1);
            }}
            emptyTitle="暂无预算科目"
            emptyDescription="维护费用与成本核算科目体系"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 3: 预算调整 */}
        <TabsContent value="adjustments" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="w-36">
              <Select
                value={adjustStatus}
                onValueChange={(v) => {
                  setAdjustStatus(String(v ?? 'ALL'));
                  setAdjustPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(PLAN_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {PLAN_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={adjustmentColumns}
            data={adjustmentsQuery.data?.items ?? []}
            rowKey={(row) => row.adjustmentId}
            loading={adjustmentsQuery.isLoading}
            pageNum={adjustPage}
            pageSize={adjustPageSize}
            total={adjustmentsQuery.data?.total ?? 0}
            onPageChange={setAdjustPage}
            onPageSizeChange={(size) => {
              setAdjustPageSize(size);
              setAdjustPage(1);
            }}
            emptyTitle="暂无预算调整记录"
            emptyDescription="点击「发起预算调整」对已生效预算进行追加、核减或调剂"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 4: 执行台账 */}
        <TabsContent value="ledgers" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="w-60">
              <Select
                value={ledgerPlanFilter}
                onValueChange={(v) => {
                  setLedgerPlanFilter(String(v ?? 'ALL'));
                  setLedgerPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => {
                      const str = String(val ?? 'ALL');
                      if (str === 'ALL') return '全部预算计划';
                      const found = planItems.find((p) => String(p.planId) === str);
                      return found ? found.planName : `计划 #${str}`;
                    }}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部预算计划</SelectItem>
                  {planItems.map((p) => (
                    <SelectItem key={p.planId} value={String(p.planId)}>
                      {p.planName} ({p.fiscalYear})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={ledgerColumns}
            data={ledgersQuery.data?.items ?? []}
            rowKey={(row) => row.ledgerId}
            loading={ledgersQuery.isLoading}
            pageNum={ledgerPage}
            pageSize={ledgerPageSize}
            total={ledgersQuery.data?.total ?? 0}
            onPageChange={setLedgerPage}
            onPageSizeChange={(size) => {
              setLedgerPageSize(size);
              setLedgerPage(1);
            }}
            emptyTitle="暂无预算执行流水"
            emptyDescription="报销、采购或付款业务占用/扣减预算后将自动生成流水"
            className="min-h-0 flex-1"
          />
        </TabsContent>
      </Tabs>

      {/* 预算执行概览抽屉 */}
      <DetailDrawer
        open={activePlan !== null}
        onOpenChange={(open) => {
          if (!open) setActivePlan(null);
        }}
        size="lg"
        approvalInstanceId={activePlan?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'budget'] })}
        title={activePlan?.planName ?? '预算执行概览'}
        description={
          activePlan
            ? `${activePlan.planNo || (activePlan.planId ?? (activePlan as { id?: number }).id ? `BP-${activePlan.planId ?? (activePlan as { id?: number }).id}` : '-')} · ${activePlan.fiscalYear || '-'} 财年 · ${activePlan.deptName || '未指定部门'}`
            : undefined
        }
        headerExtra={
          activePlan ? (
            <Badge
              tone={toBadgeTone(getStatusMeta(activePlan.status, BUDGET_STATUS_FALLBACK).tone)}
              dot
            >
              {getStatusMeta(activePlan.status, BUDGET_STATUS_FALLBACK).label}
            </Badge>
          ) : null
        }
        footer={
          activePlan ? (
            <>
              {['DRAFT', 'REJECTED'].includes((activePlan.status || '').toUpperCase()) ? (
                <Button
                  size="sm"
                  disabled={submitPlanMutation.isPending}
                  onClick={() => submitPlanMutation.mutate(activePlan.planId)}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交审批
                </Button>
              ) : (
                <Button
                  size="sm"
                  onClick={() => openCreateAdjustment(activePlan.planId)}
                >
                  <IconAdjustments className="size-3.5" stroke={1.75} />
                  发起预算调整
                </Button>
              )}
            </>
          ) : null
        }
      >
        {activePlan ? (
          <div className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <Card>
                <CardContent className="py-2.5">
                  <div className="text-[11px] text-muted-foreground">预算总额</div>
                  <div className="mt-0.5 text-base font-semibold text-foreground tabular-nums">
                    {formatMoney(activePlan.budgetAmount)}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="py-2.5">
                  <div className="text-[11px] text-muted-foreground">可用余额</div>
                  <div className="mt-0.5 text-base font-semibold text-[var(--success)] tabular-nums">
                    {formatMoney(
                      activePlan.availableAmount
                        ?? Math.max(
                          0,
                          Number(activePlan.budgetAmount ?? 0)
                            - Number(activePlan.usedAmount ?? 0)
                            - Number(activePlan.reservedAmount ?? 0),
                        ),
                    )}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="py-2.5">
                  <div className="text-[11px] text-muted-foreground">已使用金额</div>
                  <div className="mt-0.5 text-base font-semibold text-foreground tabular-nums">
                    {formatMoney(activePlan.usedAmount)}
                  </div>
                </CardContent>
              </Card>
              <Card>
                <CardContent className="py-2.5">
                  <div className="text-[11px] text-muted-foreground">审批预占金额</div>
                  <div className="mt-0.5 text-base font-semibold text-[var(--warning)] tabular-nums">
                    {formatMoney(activePlan.reservedAmount)}
                  </div>
                </CardContent>
              </Card>
            </div>

            <Card>
              <CardContent className="space-y-2 py-3">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-medium text-foreground">预算执行进度</span>
                  <span className="text-muted-foreground">
                    控制模式：
                    {(activePlan.controlMode || '').toUpperCase() === 'STRONG' ? '刚性控制' : '柔性预警'}
                  </span>
                </div>
                <UsageProgressBar rate={computeUsageRate(activePlan)} />
                <div className="flex items-center justify-between text-[11px] text-muted-foreground">
                  <span>核算科目：{activePlan.subjectName || '-'}</span>
                  <span>部门：{activePlan.deptName || '-'}</span>
                </div>
              </CardContent>
            </Card>

            {/* 关联调整记录 */}
            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">
                预算调整记录 ({drawerAdjustmentsQuery.data?.items.length ?? 0})
              </div>
              {(drawerAdjustmentsQuery.data?.items ?? []).length === 0 ? (
                <div className="rounded-[8px] border border-dashed border-border bg-muted/20 py-4 text-center text-xs text-muted-foreground">
                  暂无预算调整记录
                </div>
              ) : (
                <div className="space-y-1.5">
                  {(drawerAdjustmentsQuery.data?.items ?? []).map((adj) => (
                    <div
                      key={adj.adjustmentId}
                      className="flex items-center justify-between rounded-[8px] border border-border bg-card px-3 py-2 text-xs"
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-1.5">
                          <Badge tone={adj.adjustType === 'INCREASE' ? 'success' : 'warning'}>
                            {getOptionLabel(ADJUST_TYPE_OPTIONS, adj.adjustType)}
                          </Badge>
                          <span className="truncate text-foreground">{adj.reason || '预算额度调整'}</span>
                        </div>
                        <div className="mt-0.5 text-[11px] text-muted-foreground tabular-nums">
                          {adj.createTime || '-'}
                        </div>
                      </div>
                      <span className="shrink-0 font-semibold text-foreground tabular-nums">
                        {formatMoney(adj.adjustAmount)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* 近期执行流水 */}
            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">
                近期执行流水 ({drawerLedgersQuery.data?.items.length ?? 0})
              </div>
              {(drawerLedgersQuery.data?.items ?? []).length === 0 ? (
                <div className="rounded-[8px] border border-dashed border-border bg-muted/20 py-4 text-center text-xs text-muted-foreground">
                  暂无执行流水
                </div>
              ) : (
                <div className="space-y-1.5">
                  {(drawerLedgersQuery.data?.items ?? []).map((led) => {
                    const meta = getStatusMeta(led.actionType, BUDGET_STATUS_FALLBACK);
                    return (
                      <div
                        key={led.ledgerId}
                        className="flex items-center justify-between rounded-[8px] border border-border bg-card px-3 py-2 text-xs"
                      >
                        <div className="min-w-0">
                          <div className="flex items-center gap-1.5">
                            <Badge tone={toBadgeTone(meta.tone)}>{meta.label}</Badge>
                            <span className="truncate font-medium text-foreground">
                              {led.bizNo || led.bizType || '业务变动'}
                            </span>
                          </div>
                          <div className="mt-0.5 truncate text-[11px] text-muted-foreground">
                            {led.remark || led.createTime || '-'}
                          </div>
                        </div>
                        <div className="shrink-0 text-right tabular-nums">
                          <div className="font-medium text-foreground">{formatMoney(led.amount)}</div>
                          <div className="text-[11px] text-muted-foreground">
                            余额 {formatMoney(led.balanceAfter)}
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>
        ) : null}
      </DetailDrawer>

      {/* 新建 / 编辑预算计划弹窗 */}
      <Dialog open={planDialogOpen} onOpenChange={setPlanDialogOpen}>
        <DialogContent className="w-[540px]">
          <DialogHeader>
            <DialogTitle>{planForm.planId ? '编辑预算计划' : '新建预算编制计划'}</DialogTitle>
            <DialogDescription>设定财年、核算科目、预算额度与控制策略</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">计划名称 *</label>
              <Input
                value={planForm.planName}
                onChange={(e) => setPlanForm((p) => ({ ...p, planName: e.target.value }))}
                placeholder="例如：研发中心2026年差旅预算"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">财年 *</label>
              <Input
                type="number"
                value={planForm.fiscalYear}
                onChange={(e) => setPlanForm((p) => ({ ...p, fiscalYear: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">预算部门</label>
              <Input
                value={planForm.deptName}
                onChange={(e) => setPlanForm((p) => ({ ...p, deptName: e.target.value }))}
                placeholder="例如：研发中心"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">预算科目</label>
              <Select
                value={planForm.subjectId}
                onValueChange={(v) => setPlanForm((p) => ({ ...p, subjectId: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => {
                      const found = subjectItems.find((s) => String(s.subjectId) === String(val ?? ''));
                      return found ? `${found.subjectName} (${found.subjectCode})` : '选择预算科目';
                    }}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {subjectItems.map((sub) => (
                    <SelectItem key={sub.subjectId} value={String(sub.subjectId)}>
                      {sub.subjectName} ({sub.subjectCode})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">预算总额 (元) *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={planForm.budgetAmount}
                onChange={(e) => setPlanForm((p) => ({ ...p, budgetAmount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">控制模式</label>
              <Select
                value={planForm.controlMode}
                onValueChange={(v) => setPlanForm((p) => ({ ...p, controlMode: String(v ?? 'STRONG') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CONTROL_MODE_OPTIONS, String(val ?? 'STRONG'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CONTROL_MODE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setPlanDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={savePlanMutation.isPending}
              onClick={() => {
                if (!planForm.planName.trim()) {
                  toast.warning('请填写预算计划名称');
                  return;
                }
                if (!planForm.budgetAmount || Number(planForm.budgetAmount) <= 0) {
                  toast.warning('请填写大于 0 的预算总额');
                  return;
                }
                savePlanMutation.mutate(planForm);
              }}
            >
              保存计划
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑预算科目弹窗 */}
      <Dialog open={subjectDialogOpen} onOpenChange={setSubjectDialogOpen}>
        <DialogContent className="w-[500px]">
          <DialogHeader>
            <DialogTitle>{subjectForm.subjectId ? '编辑预算科目' : '新建预算科目'}</DialogTitle>
            <DialogDescription>定义预算编制与费用归集科目</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">科目编码 *</label>
              <Input
                value={subjectForm.subjectCode}
                onChange={(e) => setSubjectForm((p) => ({ ...p, subjectCode: e.target.value }))}
                placeholder="例如：SUB-TRAVEL-01"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">科目名称 *</label>
              <Input
                value={subjectForm.subjectName}
                onChange={(e) => setSubjectForm((p) => ({ ...p, subjectName: e.target.value }))}
                placeholder="例如：差旅交通费"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">科目分类</label>
              <Select
                value={subjectForm.category}
                onValueChange={(v) => setSubjectForm((p) => ({ ...p, category: String(v ?? 'EXPENSE') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(SUBJECT_CATEGORY_OPTIONS, String(val ?? 'EXPENSE'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {SUBJECT_CATEGORY_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">状态</label>
              <Select
                value={subjectForm.status}
                onValueChange={(v) => setSubjectForm((p) => ({ ...p, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(ENABLE_STATUS_OPTIONS, String(val ?? 'ACTIVE'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {ENABLE_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">备注</label>
              <Textarea
                value={subjectForm.remark}
                onChange={(e) => setSubjectForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="科目核算口径说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSubjectDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveSubjectMutation.isPending}
              onClick={() => {
                if (!subjectForm.subjectCode.trim() || !subjectForm.subjectName.trim()) {
                  toast.warning('请填写科目编码与名称');
                  return;
                }
                saveSubjectMutation.mutate(subjectForm);
              }}
            >
              保存科目
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发起预算调整弹窗 */}
      <Dialog open={adjustDialogOpen} onOpenChange={setAdjustDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>发起预算调整</DialogTitle>
            <DialogDescription>提交追加、核减或调剂申请以调整可用预算额度</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">目标预算计划 *</label>
              <Select
                value={adjustForm.planId}
                onValueChange={(v) => setAdjustForm((p) => ({ ...p, planId: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => {
                      const found = planItems.find((p) => String(p.planId) === String(val ?? ''));
                      return found ? `${found.planName} (${found.fiscalYear})` : '选择预算计划';
                    }}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {planItems.map((p) => (
                    <SelectItem key={p.planId} value={String(p.planId)}>
                      {p.planName} ({p.fiscalYear})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">调整类型</label>
              <Select
                value={adjustForm.adjustType}
                onValueChange={(v) => setAdjustForm((p) => ({ ...p, adjustType: String(v ?? 'INCREASE') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(ADJUST_TYPE_OPTIONS, String(val ?? 'INCREASE'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {ADJUST_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">调整金额 (元) *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={adjustForm.adjustAmount}
                onChange={(e) => setAdjustForm((p) => ({ ...p, adjustAmount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">调整原因 *</label>
              <Textarea
                value={adjustForm.reason}
                onChange={(e) => setAdjustForm((p) => ({ ...p, reason: e.target.value }))}
                placeholder="说明预算追加或核减的业务背景"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setAdjustDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={createAdjustMutation.isPending}
              onClick={() => {
                if (!adjustForm.planId) {
                  toast.warning('请选择目标预算计划');
                  return;
                }
                if (!adjustForm.adjustAmount || Number(adjustForm.adjustAmount) <= 0) {
                  toast.warning('请填写大于 0 的调整金额');
                  return;
                }
                if (!adjustForm.reason.trim()) {
                  toast.warning('请填写调整原因');
                  return;
                }
                createAdjustMutation.mutate(adjustForm);
              }}
            >
              提交调整
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
