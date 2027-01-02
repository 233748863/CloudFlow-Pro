import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCash,
  IconEdit,
  IconEye,
  IconPlane,
  IconPlus,
  IconPrinter,
  IconReceipt,
  IconRefresh,
  IconSearch,
  IconSend,
  IconSettings,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import { UnifiedFileUploader, type UploadedFileItem } from '@/components/patterns/file-uploader/UnifiedFileUploader';
import { PrintPreviewModal } from '@/components/patterns/print-preview/PrintPreviewModal';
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
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, getStatusMeta, type StatusMeta } from '@/services/oa/common';
import {
  oaFinanceApi,
  type BusinessTripVO,
  type ExpenseClaimVO,
  type ExpenseStandardVO,
  type PaymentRequestVO,
} from '@/services/oa/finance';

const APPROVAL_STATUS_OPTIONS = [
  { value: 'ALL', label: '全部状态' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'APPROVING', label: '审批中' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'PAID', label: '已打款' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELLED', label: '已取消' },
] as const;

const TRANSPORT_OPTIONS = [
  { value: 'FLIGHT', label: '飞机' },
  { value: 'TRAIN', label: '高铁 / 动车' },
  { value: 'CAR', label: '自驾 / 专车' },
  { value: 'OTHER', label: '其他交通' },
] as const;

const EXPENSE_TYPE_OPTIONS = [
  { value: 'ACCOMMODATION', label: '住宿费' },
  { value: 'HOTEL', label: '住宿费' },
  { value: 'TRANSPORT', label: '交通费' },
  { value: 'MEAL', label: '餐补 / 餐饮' },
  { value: 'ENTERTAINMENT', label: '业务招待' },
  { value: 'OFFICE', label: '办公采购' },
  { value: 'COMMUNICATION', label: '通讯费' },
  { value: 'TRAINING', label: '培训会议' },
  { value: 'OTHER', label: '其他费用' },
] as const;

const CITY_TIER_OPTIONS = [
  { value: 'ALL', label: '不限城市' },
  { value: 'TIER_1', label: '一线城市 (北上广深)' },
  { value: 'TIER_2', label: '新一线 / 省会城市' },
  { value: 'TIER_3', label: '其他城市' },
] as const;

const POSITION_LEVEL_OPTIONS = [
  { value: 'ALL', label: '全员通用' },
  { value: 'STAFF', label: '普通员工 (P1-P5)' },
  { value: 'SENIOR', label: '资深专家 (P6-P7)' },
  { value: 'MANAGER', label: '中层管理 (M1-M3)' },
  { value: 'EXEC', label: '高层管理 (VP/CXO)' },
] as const;

const UNIT_OPTIONS = [
  { value: 'DAY', label: '元 / 天' },
  { value: 'ORDER', label: '元 / 笔' },
  { value: 'TRIP', label: '元 / 次' },
  { value: 'MONTH', label: '元 / 月' },
  { value: 'PERSON_DAY', label: '元 / 人天' },
] as const;

const STD_CONTROL_OPTIONS = [
  { value: 'BLOCK', label: '超标拦截 (禁止提交)' },
  { value: 'WARN', label: '超标预警 (允许加签)' },
] as const;

const ENABLE_STATUS_OPTIONS = [
  { value: 'ACTIVE', label: '启用' },
  { value: 'INACTIVE', label: '停用' },
] as const;

const CURRENCY_OPTIONS = [
  { value: 'CNY', label: 'CNY (人民币)' },
  { value: 'USD', label: 'USD (美元)' },
  { value: 'EUR', label: 'EUR (欧元)' },
] as const;

const EXPENSE_STATUS_FALLBACK: Record<string, StatusMeta> = {
  PAID: { label: '已打款', tone: 'success' },
  INACTIVE: { label: '停用', tone: 'neutral' },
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

interface TripFormState {
  tripId?: number;
  version?: number;
  destination: string;
  startDate: string;
  endDate: string;
  days: string;
  transportMode: string;
  estimatedCost: string;
  purpose: string;
}

const EMPTY_TRIP_FORM: TripFormState = {
  destination: '',
  startDate: '',
  endDate: '',
  days: '1',
  transportMode: 'TRAIN',
  estimatedCost: '',
  purpose: '',
};

function calcInclusiveDays(start: string, end: string): string | null {
  if (!start || !end) return null;
  const s = new Date(start);
  const e = new Date(end);
  if (Number.isNaN(s.getTime()) || Number.isNaN(e.getTime()) || e < s) return null;
  const diff = Math.round((e.getTime() - s.getTime()) / 86_400_000) + 1;
  return String(Math.max(1, diff));
}

interface ExpenseLineItemForm {
  key: string;
  expenseType: string;
  expenseDate: string;
  amount: string;
  description: string;
}

interface ExpenseFormState {
  claimId?: number;
  title: string;
  tripId: string;
  budgetPlanId: string;
  projectId: string;
  remark: string;
  items: ExpenseLineItemForm[];
}

function createEmptyLineItem(): ExpenseLineItemForm {
  return {
    key: `line-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    expenseType: 'HOTEL',
    expenseDate: new Date().toISOString().slice(0, 10),
    amount: '',
    description: '',
  };
}

function createEmptyExpenseForm(): ExpenseFormState {
  return {
    title: '',
    tripId: '',
    budgetPlanId: '',
    projectId: '',
    remark: '',
    items: [createEmptyLineItem()],
  };
}

interface PaymentFormState {
  paymentId?: number;
  title: string;
  payeeName: string;
  payeeBank: string;
  payeeAccount: string;
  amount: string;
  currency: string;
  paymentDate: string;
  contractId: string;
  budgetPlanId: string;
  remark: string;
}

const EMPTY_PAYMENT_FORM: PaymentFormState = {
  title: '',
  payeeName: '',
  payeeBank: '',
  payeeAccount: '',
  amount: '',
  currency: 'CNY',
  paymentDate: '',
  contractId: '',
  budgetPlanId: '',
  remark: '',
};

interface StandardFormState {
  id?: number;
  standardCode: string;
  standardName: string;
  expenseType: string;
  cityTier: string;
  positionLevel: string;
  maxAmount: string;
  unit: string;
  controlMode: string;
  status: string;
  remark: string;
}

const EMPTY_STANDARD_FORM: StandardFormState = {
  standardCode: '',
  standardName: '',
  expenseType: 'HOTEL',
  cityTier: 'TIER_1',
  positionLevel: 'STAFF',
  maxAmount: '',
  unit: 'DAY',
  controlMode: 'WARN',
  status: 'ACTIVE',
  remark: '',
};

type DrawerEntity =
  | { kind: 'trip'; data: BusinessTripVO }
  | { kind: 'expense'; data: ExpenseClaimVO }
  | { kind: 'payment'; data: PaymentRequestVO }
  | null;

export default function ExpensePaymentCenterPage({ defaultTab = 'trips' }: { defaultTab?: string } = {}) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab(defaultTab, ['trips', 'expenses', 'payments', 'standards']);
  const [drawerEntity, setDrawerEntity] = React.useState<DrawerEntity>(null);
  const [printClaimId, setPrintClaimId] = React.useState<number | null>(null);

  // Trip tab state
  const [tripKeyword, setTripKeyword] = React.useState('');
  const [tripStatus, setTripStatus] = React.useState('ALL');
  const [tripPage, setTripPage] = React.useState(1);
  const [tripPageSize, setTripPageSize] = React.useState(20);
  const [tripDialogOpen, setTripDialogOpen] = React.useState(false);
  const [tripForm, setTripForm] = React.useState<TripFormState>(EMPTY_TRIP_FORM);

  // Expense tab state
  const [expenseKeyword, setExpenseKeyword] = React.useState('');
  const [expenseStatus, setExpenseStatus] = React.useState('ALL');
  const [expensePage, setExpensePage] = React.useState(1);
  const [expensePageSize, setExpensePageSize] = React.useState(20);
  const [expenseDialogOpen, setExpenseDialogOpen] = React.useState(false);
  const [expenseVouchers, setExpenseVouchers] = React.useState<UploadedFileItem[]>([]);
  const [expenseForm, setExpenseForm] = React.useState<ExpenseFormState>(createEmptyExpenseForm);

  // Payment tab state
  const [paymentKeyword, setPaymentKeyword] = React.useState('');
  const [paymentStatus, setPaymentStatus] = React.useState('ALL');
  const [paymentPage, setPaymentPage] = React.useState(1);
  const [paymentPageSize, setPaymentPageSize] = React.useState(20);
  const [paymentDialogOpen, setPaymentDialogOpen] = React.useState(false);
  const [paymentForm, setPaymentForm] = React.useState<PaymentFormState>(EMPTY_PAYMENT_FORM);
  const [confirmPaidTarget, setConfirmPaidTarget] = React.useState<PaymentRequestVO | null>(null);
  const [bankSerialInput, setBankSerialInput] = React.useState('');

  // Expense Standard tab state
  const [stdKeyword, setStdKeyword] = React.useState('');
  const [stdExpenseType, setStdExpenseType] = React.useState('ALL');
  const [stdCityTier, setStdCityTier] = React.useState('ALL');
  const [stdStatus, setStdStatus] = React.useState('ALL');
  const [stdPage, setStdPage] = React.useState(1);
  const [stdPageSize, setStdPageSize] = React.useState(20);
  const [stdDialogOpen, setStdDialogOpen] = React.useState(false);
  const [stdForm, setStdForm] = React.useState<StandardFormState>(EMPTY_STANDARD_FORM);

  // Queries
  const tripsQuery = useQuery({
    queryKey: ['oa-trips', tripKeyword, tripStatus, tripPage, tripPageSize],
    queryFn: () =>
      oaFinanceApi.listTrips({
        pageNum: tripPage,
        pageSize: tripPageSize,
        keyword: tripKeyword.trim() || undefined,
        destination: tripKeyword.trim() || undefined,
        status: tripStatus === 'ALL' ? undefined : tripStatus,
      }),
    enabled: tab === 'trips',
  });

  const expensesQuery = useQuery({
    queryKey: ['oa-expenses', expenseKeyword, expenseStatus, expensePage, expensePageSize],
    queryFn: () =>
      oaFinanceApi.listExpenses({
        pageNum: expensePage,
        pageSize: expensePageSize,
        keyword: expenseKeyword.trim() || undefined,
        status: expenseStatus === 'ALL' ? undefined : expenseStatus,
      }),
    enabled: tab === 'expenses',
  });

  const paymentsQuery = useQuery({
    queryKey: ['oa-payments', paymentKeyword, paymentStatus, paymentPage, paymentPageSize],
    queryFn: () =>
      oaFinanceApi.listPayments({
        pageNum: paymentPage,
        pageSize: paymentPageSize,
        keyword: paymentKeyword.trim() || undefined,
        status: paymentStatus === 'ALL' ? undefined : paymentStatus,
      }),
    enabled: tab === 'payments',
  });

  const standardsQuery = useQuery({
    queryKey: ['oa-expense-standards', stdKeyword, stdExpenseType, stdCityTier, stdStatus, stdPage, stdPageSize],
    queryFn: () =>
      oaFinanceApi.listExpenseStandards({
        pageNum: stdPage,
        pageSize: stdPageSize,
        keyword: stdKeyword.trim() || undefined,
        expenseType: stdExpenseType === 'ALL' ? undefined : stdExpenseType,
        cityTier: stdCityTier === 'ALL' ? undefined : stdCityTier,
        status: stdStatus === 'ALL' ? undefined : stdStatus,
      }),
    enabled: tab === 'standards' || expenseDialogOpen,
  });

  // Trip mutations
  const saveTripMutation = useMutation({
    mutationFn: (form: TripFormState) => {
      const payload: Partial<BusinessTripVO> = {
        id: form.tripId,
        tripId: form.tripId,
        version: form.version,
        destination: form.destination.trim(),
        startDate: form.startDate,
        endDate: form.endDate,
        days: form.days ? Number(form.days) : undefined,
        tripDays: form.days ? Number(form.days) : undefined,
        transportMode: form.transportMode,
        transportType: form.transportMode === 'FLIGHT' ? 'PLANE' : form.transportMode,
        estimatedCost: form.estimatedCost ? Number(form.estimatedCost) : 0,
        purpose: form.purpose.trim(),
        reason: form.purpose.trim(),
      };
      return form.tripId ? oaFinanceApi.updateTrip(payload) : oaFinanceApi.createTrip(payload);
    },
    onSuccess: () => {
      toast.success(tripForm.tripId ? '出差申请已更新' : '出差申请已创建');
      setTripDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-trips'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存出差申请失败')),
  });

  const submitTripMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.submitTrip(id),
    onSuccess: () => {
      toast.success('出差申请已提交审批');
      void queryClient.invalidateQueries({ queryKey: ['oa-trips'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交失败')),
  });

  const cancelTripMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.cancelTrip(id),
    onSuccess: () => {
      toast.success('出差申请已取消');
      void queryClient.invalidateQueries({ queryKey: ['oa-trips'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消失败')),
  });

  const deleteTripMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.deleteTrips([id]),
    onSuccess: () => {
      toast.success('出差申请已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-trips'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  // Expense mutations
  const saveExpenseMutation = useMutation({
    mutationFn: (form: ExpenseFormState) => {
      const cleanedItems = form.items.map((item) => ({
        expenseType: item.expenseType,
        expenseDate: item.expenseDate || undefined,
        amount: Number(item.amount || 0),
        description: item.description.trim() || undefined,
      }));
      const totalAmount = cleanedItems.reduce((sum, item) => sum + item.amount, 0);
      const payload: Partial<ExpenseClaimVO> = {
        claimId: form.claimId,
        title: form.title.trim(),
        tripId: form.tripId ? Number(form.tripId) : undefined,
        budgetPlanId: form.budgetPlanId ? Number(form.budgetPlanId) : undefined,
        projectId: form.projectId ? Number(form.projectId) : undefined,
        totalAmount,
        remark: form.remark.trim() || undefined,
        items: cleanedItems,
      };
      return form.claimId ? oaFinanceApi.updateExpense(payload) : oaFinanceApi.createExpense(payload);
    },
    onSuccess: () => {
      toast.success(expenseForm.claimId ? '报销单已更新' : '报销单已创建');
      setExpenseDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-expenses'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存报销单失败')),
  });

  const submitExpenseMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.submitExpense(id),
    onSuccess: () => {
      toast.success('报销单已提交审批');
      void queryClient.invalidateQueries({ queryKey: ['oa-expenses'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交失败')),
  });

  const cancelExpenseMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.cancelExpense(id),
    onSuccess: () => {
      toast.success('报销单已取消');
      void queryClient.invalidateQueries({ queryKey: ['oa-expenses'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消失败')),
  });

  const deleteExpenseMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.deleteExpenses([id]),
    onSuccess: () => {
      toast.success('报销单已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-expenses'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  // Payment mutations
  const savePaymentMutation = useMutation({
    mutationFn: (form: PaymentFormState) => {
      const payload: Partial<PaymentRequestVO> = {
        paymentId: form.paymentId,
        title: form.title.trim(),
        payeeName: form.payeeName.trim(),
        payeeBank: form.payeeBank.trim() || undefined,
        payeeAccount: form.payeeAccount.trim() || undefined,
        amount: Number(form.amount || 0),
        currency: form.currency || 'CNY',
        paymentDate: form.paymentDate || undefined,
        contractId: form.contractId ? Number(form.contractId) : undefined,
        budgetPlanId: form.budgetPlanId ? Number(form.budgetPlanId) : undefined,
        remark: form.remark.trim() || undefined,
      };
      return form.paymentId ? oaFinanceApi.updatePayment(payload) : oaFinanceApi.createPayment(payload);
    },
    onSuccess: () => {
      toast.success(paymentForm.paymentId ? '付款申请已更新' : '付款申请已创建');
      setPaymentDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-payments'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存付款申请失败')),
  });

  const submitPaymentMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.submitPayment(id),
    onSuccess: () => {
      toast.success('付款申请已提交审批');
      void queryClient.invalidateQueries({ queryKey: ['oa-payments'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交失败')),
  });

  const confirmPaidPaymentMutation = useMutation({
    mutationFn: ({ id, bankSerialNo }: { id: number; bankSerialNo?: string }) =>
      oaFinanceApi.confirmPaidPayment(id, { bankSerialNo }),
    onSuccess: () => {
      toast.success('已确认打款并登记回单流水');
      setConfirmPaidTarget(null);
      setBankSerialInput('');
      setDrawerEntity(null);
      void queryClient.invalidateQueries({ queryKey: ['oa-payments'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '确认打款失败')),
  });

  const cancelPaymentMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.cancelPayment(id),
    onSuccess: () => {
      toast.success('付款申请已取消');
      void queryClient.invalidateQueries({ queryKey: ['oa-payments'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消失败')),
  });

  const deletePaymentMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.deletePayments([id]),
    onSuccess: () => {
      toast.success('付款申请已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-payments'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  // Expense standard mutations
  const saveStandardMutation = useMutation({
    mutationFn: (form: StandardFormState) => {
      const payload: Partial<ExpenseStandardVO> = {
        id: form.id,
        standardCode: form.standardCode.trim() || undefined,
        standardName: form.standardName.trim(),
        expenseType: form.expenseType,
        cityTier: form.cityTier,
        positionLevel: form.positionLevel,
        maxAmount: Number(form.maxAmount || 0),
        unit: form.unit,
        controlMode: form.controlMode,
        status: form.status,
        remark: form.remark.trim() || undefined,
      };
      return form.id
        ? oaFinanceApi.updateExpenseStandard(payload)
        : oaFinanceApi.createExpenseStandard(payload);
    },
    onSuccess: () => {
      toast.success(stdForm.id ? '差旅费用标准已更新' : '差旅费用标准已创建');
      setStdDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-expense-standards'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存差旅费用标准失败')),
  });

  const deleteStandardMutation = useMutation({
    mutationFn: (id: number) => oaFinanceApi.deleteExpenseStandard(id),
    onSuccess: () => {
      toast.success('差旅费用标准已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-expense-standards'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除差旅费用标准失败')),
  });

  // Dialog openers
  const openEditTrip = (row: BusinessTripVO) => {
    setTripForm({
      tripId: row.tripId || row.id,
      version: row.version,
      destination: row.destination ?? '',
      startDate: row.startDate ?? '',
      endDate: row.endDate ?? '',
      days: row.days !== undefined ? String(row.days) : '1',
      transportMode: row.transportMode ?? 'TRAIN',
      estimatedCost: row.estimatedCost !== undefined ? String(row.estimatedCost) : '',
      purpose: row.purpose ?? row.reason ?? '',
    });
    setTripDialogOpen(true);
  };

  const openEditExpense = (row: ExpenseClaimVO) => {
    setExpenseForm({
      claimId: row.claimId,
      title: row.title ?? '',
      tripId: row.tripId ? String(row.tripId) : '',
      budgetPlanId: row.budgetPlanId ? String(row.budgetPlanId) : '',
      projectId: row.projectId ? String(row.projectId) : '',
      remark: row.remark ?? '',
      items:
        row.items && row.items.length > 0
          ? row.items.map((item, idx) => ({
              key: `edit-${item.itemId ?? idx}`,
              expenseType: item.expenseType ?? 'HOTEL',
              expenseDate: item.expenseDate ?? '',
              amount: String(item.amount ?? ''),
              description: item.description ?? '',
            }))
          : [createEmptyLineItem()],
    });
    setExpenseDialogOpen(true);
  };

  const openEditPayment = (row: PaymentRequestVO) => {
    setPaymentForm({
      paymentId: row.paymentId,
      title: row.title ?? '',
      payeeName: row.payeeName ?? '',
      payeeBank: row.payeeBank ?? '',
      payeeAccount: row.payeeAccount ?? '',
      amount: String(row.amount ?? ''),
      currency: row.currency ?? 'CNY',
      paymentDate: row.paymentDate ?? '',
      contractId: row.contractId ? String(row.contractId) : '',
      budgetPlanId: row.budgetPlanId ? String(row.budgetPlanId) : '',
      remark: row.remark ?? '',
    });
    setPaymentDialogOpen(true);
  };

  const openEditStandard = (row: ExpenseStandardVO) => {
    setStdForm({
      id: row.id,
      standardCode: row.standardCode ?? '',
      standardName: row.standardName ?? '',
      expenseType: row.expenseType ?? 'HOTEL',
      cityTier: row.cityTier ?? 'TIER_1',
      positionLevel: row.positionLevel ?? 'STAFF',
      maxAmount: String(row.maxAmount ?? ''),
      unit: row.unit ?? 'DAY',
      controlMode: row.controlMode ?? 'WARN',
      status: row.status ?? 'ACTIVE',
      remark: row.remark ?? '',
    });
    setStdDialogOpen(true);
  };

  const expenseDraftTotal = React.useMemo(
    () => expenseForm.items.reduce((sum, item) => sum + Number(item.amount || 0), 0),
    [expenseForm.items],
  );

  // Columns
  const tripColumns: DataTableColumn<BusinessTripVO>[] = [
    {
      key: 'tripNo',
      title: '出差单号 / 目的地',
      width: 210,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.destination}</div>
          <div className="truncate text-[11px] text-muted-foreground tabular-nums">
            {row.tripNo || `TRIP-${row.tripId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'dates',
      title: '起止日期 / 天数',
      width: 195,
      render: (row) => (
        <div className="tabular-nums">
          <div className="text-foreground">
            {row.startDate} ~ {row.endDate}
          </div>
          <div className="text-[11px] text-muted-foreground">共 {row.days ?? '-'} 天</div>
        </div>
      ),
    },
    {
      key: 'transportMode',
      title: '交通方式',
      width: 100,
      render: (row) => (
        <Badge tone="info">{getOptionLabel(TRANSPORT_OPTIONS, row.transportMode)}</Badge>
      ),
    },
    {
      key: 'estimatedCost',
      title: '预估费用',
      align: 'right',
      width: 120,
      render: (row) => (
        <span className="font-medium text-foreground tabular-nums">
          {formatMoney(row.estimatedCost)}
        </span>
      ),
    },
    {
      key: 'applicant',
      title: '申请人 / 部门',
      width: 140,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.applicantName || '-'}</div>
          {row.deptName ? (
            <div className="truncate text-[11px] text-muted-foreground">{row.deptName}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'purpose',
      title: '出差事由',
      render: (row) => (
        <span className="block max-w-[220px] truncate text-xs text-muted-foreground">
          {row.purpose || '-'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, EXPENSE_STATUS_FALLBACK);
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
      width: 205,
      render: (row) => {
        const st = (row.status || '').toUpperCase();
        const isDraft = st === 'DRAFT' || st === 'REJECTED' || st === '';
        const canCancel = st === 'DRAFT' || st === 'APPROVING';
        const canDelete = st === 'DRAFT' || st === 'CANCELLED' || st === 'REJECTED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(event) => event.stopPropagation()}
          >
            <Button
              size="xs"
              variant="ghost"
              onClick={() => setDrawerEntity({ kind: 'trip', data: row })}
            >
              <IconEye className="size-3.5" stroke={1.75} />
            </Button>
            {isDraft ? (
              <>
                <Button size="xs" variant="ghost" onClick={() => openEditTrip(row)}>
                  <IconEdit className="size-3.5" stroke={1.75} />
                </Button>
                <Button
                  size="xs"
                  variant="outline"
                  disabled={submitTripMutation.isPending}
                  onClick={() => submitTripMutation.mutate(row.tripId)}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交
                </Button>
              </>
            ) : null}
            {canCancel ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={cancelTripMutation.isPending}
                onClick={() => cancelTripMutation.mutate(row.tripId)}
                title="取消申请"
              >
                <IconBan className="size-3.5 text-muted-foreground" stroke={1.75} />
              </Button>
            ) : null}
            {canDelete ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={deleteTripMutation.isPending}
                onClick={() => deleteTripMutation.mutate(row.tripId)}
                title="删除申请"
              >
                <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const expenseColumns: DataTableColumn<ExpenseClaimVO>[] = [
    {
      key: 'title',
      title: '报销单标题 / 编号',
      width: 240,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          <div className="truncate text-[11px] text-muted-foreground tabular-nums">
            {row.claimNo || `EXP-${row.claimId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'applicant',
      title: '报销人 / 部门',
      width: 145,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.applicantName || '-'}</div>
          {row.deptName ? (
            <div className="truncate text-[11px] text-muted-foreground">{row.deptName}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'totalAmount',
      title: '报销总额',
      align: 'right',
      width: 130,
      render: (row) => (
        <span className="font-semibold text-foreground tabular-nums">
          {formatMoney(row.totalAmount)}
        </span>
      ),
    },
    {
      key: 'itemsCount',
      title: '明细项',
      width: 80,
      align: 'center',
      render: (row) => <Badge tone="neutral">{row.items?.length ?? 0} 条</Badge>,
    },
    {
      key: 'refs',
      title: '关联单据',
      width: 150,
      render: (row) => (
        <div className="flex flex-wrap gap-1 text-[11px] text-muted-foreground tabular-nums">
          {row.tripId ? <Badge tone="info">出差 #{row.tripId}</Badge> : null}
          {row.budgetPlanId ? <Badge tone="purple">预算 #{row.budgetPlanId}</Badge> : null}
          {!row.tripId && !row.budgetPlanId ? '-' : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, EXPENSE_STATUS_FALLBACK);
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
      width: 145,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">{row.createTime || '-'}</span>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 205,
      render: (row) => {
        const st = (row.status || '').toUpperCase();
        const isDraft = st === 'DRAFT' || st === 'REJECTED' || st === '';
        const canCancel = st === 'DRAFT' || st === 'APPROVING';
        const canDelete = st === 'DRAFT' || st === 'CANCELLED' || st === 'REJECTED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(event) => event.stopPropagation()}
          >
            <Button
              size="xs"
              variant="ghost"
              onClick={() => setDrawerEntity({ kind: 'expense', data: row })}
            >
              <IconEye className="size-3.5" stroke={1.75} />
            </Button>
            {isDraft ? (
              <>
                <Button size="xs" variant="ghost" onClick={() => openEditExpense(row)}>
                  <IconEdit className="size-3.5" stroke={1.75} />
                </Button>
                <Button
                  size="xs"
                  variant="outline"
                  disabled={submitExpenseMutation.isPending}
                  onClick={() => submitExpenseMutation.mutate(row.claimId)}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交
                </Button>
              </>
            ) : null}
            {canCancel ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={cancelExpenseMutation.isPending}
                onClick={() => cancelExpenseMutation.mutate(row.claimId)}
                title="取消报销"
              >
                <IconBan className="size-3.5 text-muted-foreground" stroke={1.75} />
              </Button>
            ) : null}
            {canDelete ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={deleteExpenseMutation.isPending}
                onClick={() => deleteExpenseMutation.mutate(row.claimId)}
                title="删除报销"
              >
                <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const paymentColumns: DataTableColumn<PaymentRequestVO>[] = [
    {
      key: 'title',
      title: '付款单标题 / 编号',
      width: 230,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          <div className="truncate text-[11px] text-muted-foreground tabular-nums">
            {row.paymentNo || `PAY-${row.paymentId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'payee',
      title: '收款方信息',
      width: 210,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.payeeName}</div>
          <div className="truncate text-[11px] text-muted-foreground tabular-nums">
            {[row.payeeBank, row.payeeAccount].filter(Boolean).join(' · ') || '-'}
          </div>
        </div>
      ),
    },
    {
      key: 'amount',
      title: '付款金额',
      align: 'right',
      width: 130,
      render: (row) => (
        <span className="font-semibold text-foreground tabular-nums">
          {formatMoney(row.amount, row.currency === 'USD' ? '$' : row.currency === 'EUR' ? '€' : '¥')}
        </span>
      ),
    },
    {
      key: 'paymentDate',
      title: '计划付款日',
      width: 115,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">{row.paymentDate || '-'}</span>
      ),
    },
    {
      key: 'refs',
      title: '关联合同 / 预算',
      width: 150,
      render: (row) => (
        <div className="flex flex-wrap gap-1 tabular-nums">
          {row.contractId ? <Badge tone="info">合同 #{row.contractId}</Badge> : null}
          {row.budgetPlanId ? <Badge tone="purple">预算 #{row.budgetPlanId}</Badge> : null}
          {!row.contractId && !row.budgetPlanId ? (
            <span className="text-xs text-muted-foreground">-</span>
          ) : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, EXPENSE_STATUS_FALLBACK);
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
      width: 205,
      render: (row) => {
        const st = (row.status || '').toUpperCase();
        const isDraft = st === 'DRAFT' || st === 'REJECTED' || st === '';
        const canCancel = st === 'DRAFT' || st === 'APPROVING';
        const canDelete = st === 'DRAFT' || st === 'CANCELLED' || st === 'REJECTED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(event) => event.stopPropagation()}
          >
            <Button
              size="xs"
              variant="ghost"
              onClick={() => setDrawerEntity({ kind: 'payment', data: row })}
            >
              <IconEye className="size-3.5" stroke={1.75} />
            </Button>
            {isDraft ? (
              <>
                <Button size="xs" variant="ghost" onClick={() => openEditPayment(row)}>
                  <IconEdit className="size-3.5" stroke={1.75} />
                </Button>
                <Button
                  size="xs"
                  variant="outline"
                  disabled={submitPaymentMutation.isPending}
                  onClick={() => submitPaymentMutation.mutate(row.paymentId)}
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交
                </Button>
              </>
            ) : null}
            {canCancel ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={cancelPaymentMutation.isPending}
                onClick={() => cancelPaymentMutation.mutate(row.paymentId)}
                title="取消付款"
              >
                <IconBan className="size-3.5 text-muted-foreground" stroke={1.75} />
              </Button>
            ) : null}
            {canDelete ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={deletePaymentMutation.isPending}
                onClick={() => deletePaymentMutation.mutate(row.paymentId)}
                title="删除付款"
              >
                <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const standardColumns: DataTableColumn<ExpenseStandardVO>[] = [
    {
      key: 'standardName',
      title: '标准名称 / 编码',
      width: 210,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.standardName}</div>
          <div className="truncate font-mono text-[11px] text-muted-foreground">
            {row.standardCode || `STD-${row.id}`}
          </div>
        </div>
      ),
    },
    {
      key: 'expenseType',
      title: '费用类型',
      width: 105,
      render: (row) => (
        <Badge tone="info">{getOptionLabel(EXPENSE_TYPE_OPTIONS, row.expenseType)}</Badge>
      ),
    },
    {
      key: 'cityTier',
      title: '城市等级',
      width: 145,
      render: (row) => (
        <span className="text-xs text-foreground">
          {getOptionLabel(CITY_TIER_OPTIONS, row.cityTier, '不限城市')}
        </span>
      ),
    },
    {
      key: 'positionLevel',
      title: '适用职级',
      width: 135,
      render: (row) => (
        <span className="text-xs text-foreground">
          {getOptionLabel(POSITION_LEVEL_OPTIONS, row.positionLevel, '全员通用')}
        </span>
      ),
    },
    {
      key: 'maxAmount',
      title: '费用上限',
      align: 'right',
      width: 140,
      render: (row) => (
        <span className="font-semibold text-foreground tabular-nums">
          {formatMoney(row.maxAmount)}{' '}
          <span className="text-[11px] font-normal text-muted-foreground">
            / {getOptionLabel(UNIT_OPTIONS, row.unit, '天').replace('元 / ', '')}
          </span>
        </span>
      ),
    },
    {
      key: 'controlMode',
      title: '管控策略',
      width: 110,
      render: (row) => (
        <Badge tone={(row.controlMode || '').toUpperCase() === 'BLOCK' ? 'danger' : 'warning'}>
          {(row.controlMode || '').toUpperCase() === 'BLOCK' ? '超标拦截' : '超标预警'}
        </Badge>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 85,
      render: (row) => {
        const meta = getStatusMeta(row.status, EXPENSE_STATUS_FALLBACK);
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
      width: 125,
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="ghost" onClick={() => openEditStandard(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
            编辑
          </Button>
          <Button
            size="xs"
            variant="ghost"
            disabled={deleteStandardMutation.isPending}
            onClick={() => deleteStandardMutation.mutate(row.id)}
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const handleRefresh = () => {
    if (tab === 'trips') void tripsQuery.refetch();
    else if (tab === 'expenses') void expensesQuery.refetch();
    else if (tab === 'payments') void paymentsQuery.refetch();
    else void standardsQuery.refetch();
  };

  const renderPrimaryAction = () => {
    if (tab === 'trips') {
      return (
        <Button
          size="sm"
          onClick={() => {
            setTripForm(EMPTY_TRIP_FORM);
            setTripDialogOpen(true);
          }}
        >
          <IconPlus className="size-3.5" stroke={2} />
          新建出差申请
        </Button>
      );
    }
    if (tab === 'expenses') {
      return (
        <Button
          size="sm"
          onClick={() => {
            setExpenseForm(createEmptyExpenseForm());
            setExpenseDialogOpen(true);
          }}
        >
          <IconPlus className="size-3.5" stroke={2} />
          新建报销单
        </Button>
      );
    }
    if (tab === 'payments') {
      return (
        <Button
          size="sm"
          onClick={() => {
            setPaymentForm(EMPTY_PAYMENT_FORM);
            setPaymentDialogOpen(true);
          }}
        >
          <IconPlus className="size-3.5" stroke={2} />
          新建付款申请
        </Button>
      );
    }
    return (
      <Button
        size="sm"
        onClick={() => {
          setStdForm(EMPTY_STANDARD_FORM);
          setStdDialogOpen(true);
        }}
      >
        <IconPlus className="size-3.5" stroke={2} />
        新增费用标准
      </Button>
    );
  };

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="费控报销与付款中心"
        badge={<Badge tone="info">OA 费控</Badge>}
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => navigate('/office/accounting')}>
              总账凭证与银行对账
            </Button>
            <Button size="sm" variant="outline" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {renderPrimaryAction()}
          </>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => setTab(String(v))}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="trips">
            <IconPlane className="size-3.5" stroke={1.75} />
            出差申请
          </TabsTrigger>
          <TabsTrigger value="expenses">
            <IconReceipt className="size-3.5" stroke={1.75} />
            费用报销
          </TabsTrigger>
          <TabsTrigger value="payments">
            <IconCash className="size-3.5" stroke={1.75} />
            付款申请
          </TabsTrigger>
          <TabsTrigger value="standards">
            <IconSettings className="size-3.5" stroke={1.75} />
            差旅费用标准配置
          </TabsTrigger>
        </TabsList>

        {/* Tab 1: 出差申请 */}
        <TabsContent value="trips" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-60">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={tripKeyword}
                onChange={(e) => {
                  setTripKeyword(e.target.value);
                  setTripPage(1);
                }}
                placeholder="搜索目的地或单号..."
                className="pl-8"
              />
            </div>
            <div className="w-36">
              <Select
                value={tripStatus}
                onValueChange={(v) => {
                  setTripStatus(String(v ?? 'ALL'));
                  setTripPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(APPROVAL_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {APPROVAL_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={tripColumns}
            data={tripsQuery.data?.items ?? []}
            rowKey={(row) => row.tripId}
            loading={tripsQuery.isLoading}
            pageNum={tripPage}
            pageSize={tripPageSize}
            total={tripsQuery.data?.total ?? 0}
            onPageChange={setTripPage}
            onPageSizeChange={(size) => {
              setTripPageSize(size);
              setTripPage(1);
            }}
            onRowClick={(row) => setDrawerEntity({ kind: 'trip', data: row })}
            emptyTitle="暂无出差申请"
            emptyDescription="点击「新建出差申请」发起差旅审批"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 2: 费用报销 */}
        <TabsContent value="expenses" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-60">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={expenseKeyword}
                onChange={(e) => {
                  setExpenseKeyword(e.target.value);
                  setExpensePage(1);
                }}
                placeholder="搜索报销标题或单号..."
                className="pl-8"
              />
            </div>
            <div className="w-36">
              <Select
                value={expenseStatus}
                onValueChange={(v) => {
                  setExpenseStatus(String(v ?? 'ALL'));
                  setExpensePage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(APPROVAL_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {APPROVAL_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={expenseColumns}
            data={expensesQuery.data?.items ?? []}
            rowKey={(row) => row.claimId}
            loading={expensesQuery.isLoading}
            pageNum={expensePage}
            pageSize={expensePageSize}
            total={expensesQuery.data?.total ?? 0}
            onPageChange={setExpensePage}
            onPageSizeChange={(size) => {
              setExpensePageSize(size);
              setExpensePage(1);
            }}
            onRowClick={(row) => setDrawerEntity({ kind: 'expense', data: row })}
            emptyTitle="暂无费用报销单"
            emptyDescription="点击「新建报销单」录入费用明细并提交审批"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 3: 付款申请 */}
        <TabsContent value="payments" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-60">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={paymentKeyword}
                onChange={(e) => {
                  setPaymentKeyword(e.target.value);
                  setPaymentPage(1);
                }}
                placeholder="搜索付款标题、收款方..."
                className="pl-8"
              />
            </div>
            <div className="w-36">
              <Select
                value={paymentStatus}
                onValueChange={(v) => {
                  setPaymentStatus(String(v ?? 'ALL'));
                  setPaymentPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(APPROVAL_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {APPROVAL_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={paymentColumns}
            data={paymentsQuery.data?.items ?? []}
            rowKey={(row) => row.paymentId}
            loading={paymentsQuery.isLoading}
            pageNum={paymentPage}
            pageSize={paymentPageSize}
            total={paymentsQuery.data?.total ?? 0}
            onPageChange={setPaymentPage}
            onPageSizeChange={(size) => {
              setPaymentPageSize(size);
              setPaymentPage(1);
            }}
            onRowClick={(row) => setDrawerEntity({ kind: 'payment', data: row })}
            emptyTitle="暂无付款申请"
            emptyDescription="点击「新建付款申请」发起对公或供应商付款"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 4: 差旅费用标准配置 */}
        <TabsContent value="standards" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-56">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={stdKeyword}
                onChange={(e) => {
                  setStdKeyword(e.target.value);
                  setStdPage(1);
                }}
                placeholder="搜索标准名称或编码..."
                className="pl-8"
              />
            </div>

            <div className="w-36">
              <Select
                value={stdExpenseType}
                onValueChange={(v) => {
                  setStdExpenseType(String(v ?? 'ALL'));
                  setStdPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部费用类型'
                        : getOptionLabel(EXPENSE_TYPE_OPTIONS, String(val ?? ''), '全部费用类型')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部费用类型</SelectItem>
                  {EXPENSE_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="w-40">
              <Select
                value={stdCityTier}
                onValueChange={(v) => {
                  setStdCityTier(String(v ?? 'ALL'));
                  setStdPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部城市等级'
                        : getOptionLabel(CITY_TIER_OPTIONS, String(val ?? ''), '全部城市等级')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CITY_TIER_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="w-28">
              <Select
                value={stdStatus}
                onValueChange={(v) => {
                  setStdStatus(String(v ?? 'ALL'));
                  setStdPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部状态'
                        : getOptionLabel(ENABLE_STATUS_OPTIONS, String(val ?? ''), '全部状态')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  {ENABLE_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={standardColumns}
            data={standardsQuery.data?.items ?? []}
            rowKey={(row) => row.id}
            loading={standardsQuery.isLoading}
            pageNum={stdPage}
            pageSize={stdPageSize}
            total={standardsQuery.data?.total ?? 0}
            onPageChange={setStdPage}
            onPageSizeChange={(size) => {
              setStdPageSize(size);
              setStdPage(1);
            }}
            emptyTitle="暂无差旅费用标准"
            emptyDescription="配置不同城市等级与职级的住宿、餐补及交通限额规则"
            className="min-h-0 flex-1"
          />
        </TabsContent>
      </Tabs>

      {/* 通用详情抽屉 */}
      <DetailDrawer
        open={drawerEntity !== null}
        onOpenChange={(open) => {
          if (!open) setDrawerEntity(null);
        }}
        size="lg"
        approvalInstanceId={drawerEntity?.data.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'finance'] })}
        title={
          drawerEntity?.kind === 'trip'
            ? `出差申请 · ${drawerEntity.data.destination}`
            : drawerEntity?.kind === 'expense'
              ? drawerEntity.data.title
              : drawerEntity?.kind === 'payment'
                ? drawerEntity.data.title
                : '单据详情'
        }
        description={
          drawerEntity?.kind === 'trip'
            ? drawerEntity.data.tripNo || `TRIP-${drawerEntity.data.tripId}`
            : drawerEntity?.kind === 'expense'
              ? drawerEntity.data.claimNo || `EXP-${drawerEntity.data.claimId}`
              : drawerEntity?.kind === 'payment'
                ? drawerEntity.data.paymentNo || `PAY-${drawerEntity.data.paymentId}`
                : undefined
        }
        headerExtra={
          drawerEntity ? (
            <div className="flex items-center gap-2">
              {drawerEntity.kind === 'expense' ? (
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() => setPrintClaimId(drawerEntity.data.claimId)}
                >
                  <IconPrinter className="size-3.5" stroke={1.75} />
                  套打预览
                </Button>
              ) : null}
              <Badge
                tone={toBadgeTone(
                  getStatusMeta(drawerEntity.data.status, EXPENSE_STATUS_FALLBACK).tone,
                )}
                dot
              >
                {getStatusMeta(drawerEntity.data.status, EXPENSE_STATUS_FALLBACK).label}
              </Badge>
            </div>
          ) : null
        }
      >
        {drawerEntity?.kind === 'trip' ? (
          <Card>
            <CardContent className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <div className="text-muted-foreground">目的地</div>
                <div className="mt-0.5 font-medium text-foreground">{drawerEntity.data.destination}</div>
              </div>
              <div>
                <div className="text-muted-foreground">交通方式</div>
                <div className="mt-0.5 text-foreground">
                  {getOptionLabel(TRANSPORT_OPTIONS, drawerEntity.data.transportMode)}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">出行日期</div>
                <div className="mt-0.5 text-foreground tabular-nums">
                  {drawerEntity.data.startDate} ~ {drawerEntity.data.endDate} ({drawerEntity.data.days ?? '-'} 天)
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">预估费用</div>
                <div className="mt-0.5 font-semibold text-foreground tabular-nums">
                  {formatMoney(drawerEntity.data.estimatedCost)}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">申请人 / 部门</div>
                <div className="mt-0.5 text-foreground">
                  {drawerEntity.data.applicantName || '-'} / {drawerEntity.data.deptName || '-'}
                </div>
              </div>
              <div className="col-span-2">
                <div className="text-muted-foreground">出差事由</div>
                <div className="mt-0.5 text-foreground">{drawerEntity.data.purpose || '-'}</div>
              </div>
            </CardContent>
          </Card>
        ) : drawerEntity?.kind === 'expense' ? (
          <div className="space-y-4">
            <Card>
              <CardContent className="grid grid-cols-2 gap-3 text-xs">
                <div>
                  <div className="text-muted-foreground">报销总额</div>
                  <div className="mt-0.5 text-base font-semibold text-foreground tabular-nums">
                    {formatMoney(drawerEntity.data.totalAmount)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">报销人 / 部门</div>
                  <div className="mt-0.5 text-foreground">
                    {drawerEntity.data.applicantName || '-'} / {drawerEntity.data.deptName || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">关联出差单</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {drawerEntity.data.tripId ? `#${drawerEntity.data.tripId}` : '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">关联预算计划</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {drawerEntity.data.budgetPlanId ? `#${drawerEntity.data.budgetPlanId}` : '-'}
                  </div>
                </div>
                {drawerEntity.data.remark ? (
                  <div className="col-span-2">
                    <div className="text-muted-foreground">备注</div>
                    <div className="mt-0.5 text-foreground">{drawerEntity.data.remark}</div>
                  </div>
                ) : null}
              </CardContent>
            </Card>
            <div className="space-y-2">
              <div className="text-xs font-semibold text-foreground">
                费用明细 ({drawerEntity.data.items?.length ?? 0})
              </div>
              {(drawerEntity.data.items ?? []).length === 0 ? (
                <div className="rounded-[8px] border border-dashed border-border bg-muted/20 py-4 text-center text-xs text-muted-foreground">
                  暂无明细项
                </div>
              ) : (
                <div className="space-y-1.5">
                  {(drawerEntity.data.items ?? []).map((item, idx) => (
                    <div
                      key={item.itemId ?? idx}
                      className="flex items-center justify-between rounded-[8px] border border-border bg-card px-3 py-2 text-xs"
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-1.5">
                          <Badge tone="info">
                            {getOptionLabel(EXPENSE_TYPE_OPTIONS, item.expenseType)}
                          </Badge>
                          <span className="text-muted-foreground tabular-nums">
                            {item.expenseDate || '-'}
                          </span>
                        </div>
                        {item.description ? (
                          <div className="mt-0.5 text-foreground">{item.description}</div>
                        ) : null}
                      </div>
                      <span className="shrink-0 font-semibold text-foreground tabular-nums">
                        {formatMoney(item.amount)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        ) : drawerEntity?.kind === 'payment' ? (
          <Card>
            <CardContent className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <div className="text-muted-foreground">付款金额</div>
                <div className="mt-0.5 text-base font-semibold text-foreground tabular-nums">
                  {formatMoney(
                    drawerEntity.data.amount,
                    drawerEntity.data.currency === 'USD' ? '$' : '¥',
                  )}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">计划付款日</div>
                <div className="mt-0.5 text-foreground tabular-nums">
                  {drawerEntity.data.paymentDate || '-'}
                </div>
              </div>
              <div className="col-span-2">
                <div className="text-muted-foreground">收款方名称</div>
                <div className="mt-0.5 font-medium text-foreground">
                  {drawerEntity.data.payeeName}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">开户行</div>
                <div className="mt-0.5 text-foreground">{drawerEntity.data.payeeBank || '-'}</div>
              </div>
              <div>
                <div className="text-muted-foreground">收款账号</div>
                <div className="mt-0.5 font-mono text-foreground">
                  {drawerEntity.data.payeeAccount || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">关联合同</div>
                <div className="mt-0.5 text-foreground tabular-nums">
                  {drawerEntity.data.contractId ? `合同 #${drawerEntity.data.contractId}` : '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">关联预算计划</div>
                <div className="mt-0.5 text-foreground tabular-nums">
                  {drawerEntity.data.budgetPlanId ? `预算 #${drawerEntity.data.budgetPlanId}` : '-'}
                </div>
              </div>
            {drawerEntity.data.bankSerialNo ? (
                <div>
                  <div className="text-muted-foreground">银行回单流水号</div>
                  <div className="mt-0.5 font-mono text-foreground">{drawerEntity.data.bankSerialNo}</div>
                </div>
              ) : null}
              {drawerEntity.data.paidTime ? (
                <div>
                  <div className="text-muted-foreground">打款时间</div>
                  <div className="mt-0.5 tabular-nums text-foreground">{drawerEntity.data.paidTime}</div>
                </div>
              ) : null}
              {drawerEntity.data.remark ? (
                <div className="col-span-2">
                  <div className="text-muted-foreground">付款说明</div>
                  <div className="mt-0.5 text-foreground">{drawerEntity.data.remark}</div>
                </div>
              ) : null}
              {(drawerEntity.data.status || '').toUpperCase() === 'APPROVED' ? (
                <div className="col-span-2 flex justify-end pt-2">
                  <Button
                    size="sm"
                    onClick={() => {
                      setConfirmPaidTarget(drawerEntity.data);
                      setBankSerialInput(drawerEntity.data.bankSerialNo ?? '');
                    }}
                  >
                    确认打款并登记回单
                  </Button>
                </div>
              ) : null}
            </CardContent>
          </Card>
        ) : null}
      </DetailDrawer>

      {/* 新建 / 编辑出差弹窗 */}
      <Dialog open={tripDialogOpen} onOpenChange={setTripDialogOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>{tripForm.tripId ? '编辑出差申请' : '新建出差申请'}</DialogTitle>
            <DialogDescription>填写行程目的地、起止时间与预估差旅预算</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">目的地 *</label>
              <Input
                value={tripForm.destination}
                onChange={(e) => setTripForm((p) => ({ ...p, destination: e.target.value }))}
                placeholder="例如：上海 / 深圳"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">开始日期 *</label>
              <Input
                type="date"
                value={tripForm.startDate}
                onChange={(e) => {
                  const nextStart = e.target.value;
                  setTripForm((p) => ({
                    ...p,
                    startDate: nextStart,
                    days: calcInclusiveDays(nextStart, p.endDate) ?? p.days,
                  }));
                }}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">结束日期 *</label>
              <Input
                type="date"
                value={tripForm.endDate}
                onChange={(e) => {
                  const nextEnd = e.target.value;
                  setTripForm((p) => ({
                    ...p,
                    endDate: nextEnd,
                    days: calcInclusiveDays(p.startDate, nextEnd) ?? p.days,
                  }));
                }}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">出差天数</label>
              <Input
                type="number"
                min="0.5"
                step="0.5"
                value={tripForm.days}
                onChange={(e) => setTripForm((p) => ({ ...p, days: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">交通方式</label>
              <Select
                value={tripForm.transportMode}
                onValueChange={(v) => setTripForm((p) => ({ ...p, transportMode: String(v ?? 'TRAIN') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(TRANSPORT_OPTIONS, String(val ?? 'TRAIN'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {TRANSPORT_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">预估总费用 (元)</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={tripForm.estimatedCost}
                onChange={(e) => setTripForm((p) => ({ ...p, estimatedCost: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">出差事由 *</label>
              <Textarea
                value={tripForm.purpose}
                onChange={(e) => setTripForm((p) => ({ ...p, purpose: e.target.value }))}
                placeholder="说明拜访客户、交付实施或会议事项"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTripDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveTripMutation.isPending}
              onClick={() => {
                if (!tripForm.destination.trim() || !tripForm.startDate || !tripForm.endDate) {
                  toast.warning('请填写目的地与起止日期');
                  return;
                }
                if (!tripForm.purpose.trim()) {
                  toast.warning('请填写出差事由');
                  return;
                }
                saveTripMutation.mutate(tripForm);
              }}
            >
              保存出差单
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑费用报销弹窗（动态明细行） */}
      <Dialog open={expenseDialogOpen} onOpenChange={setExpenseDialogOpen}>
        <DialogContent className="w-[700px]">
          <DialogHeader>
            <DialogTitle>{expenseForm.claimId ? '编辑费用报销单' : '新建费用报销单'}</DialogTitle>
            <DialogDescription>
              支持动态增删报销明细项，系统将实时汇总总额并与差旅标准自动比对
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-4 overflow-y-auto px-4 py-4 sm:px-5">
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <div className="space-y-1 sm:col-span-3">
                <label className="text-xs font-medium text-foreground">报销标题 *</label>
                <Input
                  value={expenseForm.title}
                  onChange={(e) => setExpenseForm((p) => ({ ...p, title: e.target.value }))}
                  placeholder="例如：4月华东客户回访差旅报销"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-foreground">关联出差单</label>
                <BusinessEntityPicker
                  entityType="trip"
                  placeholder="选择关联出差单（可选）"
                  value={expenseForm.tripId ? Number(expenseForm.tripId) : undefined}
                  onChange={(id) => setExpenseForm((p) => ({ ...p, tripId: id ? String(id) : '' }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-foreground">关联预算计划</label>
                <BusinessEntityPicker
                  entityType="budget"
                  placeholder="选择关联预算计划（可选）"
                  value={expenseForm.budgetPlanId ? Number(expenseForm.budgetPlanId) : undefined}
                  onChange={(id) => setExpenseForm((p) => ({ ...p, budgetPlanId: id ? String(id) : '' }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-foreground">关联项目</label>
                <BusinessEntityPicker
                  entityType="project"
                  placeholder="选择关联项目（可选）"
                  value={expenseForm.projectId ? Number(expenseForm.projectId) : undefined}
                  onChange={(id) => setExpenseForm((p) => ({ ...p, projectId: id ? String(id) : '' }))}
                />
              </div>
            </div>

            {/* 动态报销明细 */}
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="text-xs font-semibold text-foreground">费用明细项 *</span>
                  <Badge tone="info" count={expenseForm.items.length} />
                </div>
                <div className="flex items-center gap-3">
                  <span className="text-xs text-muted-foreground tabular-nums">
                    合计：<strong className="text-foreground">{formatMoney(expenseDraftTotal)}</strong>
                  </span>
                  <Button
                    type="button"
                    size="xs"
                    variant="outline"
                    onClick={() =>
                      setExpenseForm((p) => ({
                        ...p,
                        items: [...p.items, createEmptyLineItem()],
                      }))
                    }
                  >
                    <IconPlus className="size-3.5" stroke={2} />
                    添加明细行
                  </Button>
                </div>
              </div>

              <div className="space-y-2.5">
                {expenseForm.items.map((line, index) => (
                  <div
                    key={line.key}
                    className="grid grid-cols-1 items-center gap-2 rounded-[10px] border border-border bg-muted/20 p-3 sm:grid-cols-12 sm:p-2"
                  >
                    <div className="flex items-center justify-between text-xs font-medium text-muted-foreground sm:hidden">
                      <span>明细 #{index + 1}</span>
                      <Button
                        type="button"
                        size="xs"
                        variant="ghost"
                        disabled={expenseForm.items.length <= 1}
                        onClick={() =>
                          setExpenseForm((p) => ({
                            ...p,
                            items: p.items.filter((it) => it.key !== line.key),
                          }))
                        }
                      >
                        <IconTrash className="mr-1 size-3.5 text-destructive" stroke={1.75} />
                        删除
                      </Button>
                    </div>
                    <div className="sm:col-span-3">
                      <Select
                        value={line.expenseType}
                        onValueChange={(v) =>
                          setExpenseForm((p) => ({
                            ...p,
                            items: p.items.map((it) =>
                              it.key === line.key ? { ...it, expenseType: String(v ?? 'HOTEL') } : it,
                            ),
                          }))
                        }
                      >
                        <SelectTrigger>
                          <SelectValue>
                            {(val) => getOptionLabel(EXPENSE_TYPE_OPTIONS, String(val ?? 'HOTEL'))}
                          </SelectValue>
                        </SelectTrigger>
                        <SelectContent>
                          {EXPENSE_TYPE_OPTIONS.map((opt) => (
                            <SelectItem key={opt.value} value={opt.value}>
                              {opt.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                    <div className="sm:col-span-3">
                      <Input
                        type="date"
                        value={line.expenseDate}
                        onChange={(e) =>
                          setExpenseForm((p) => ({
                            ...p,
                            items: p.items.map((it) =>
                              it.key === line.key ? { ...it, expenseDate: e.target.value } : it,
                            ),
                          }))
                        }
                      />
                    </div>
                    <div className="sm:col-span-2">
                      <Input
                        type="number"
                        min="0"
                        step="0.01"
                        placeholder="金额(元)"
                        value={line.amount}
                        onChange={(e) =>
                          setExpenseForm((p) => ({
                            ...p,
                            items: p.items.map((it) =>
                              it.key === line.key ? { ...it, amount: e.target.value } : it,
                            ),
                          }))
                        }
                      />
                    </div>
                    <div className="sm:col-span-3">
                      <Input
                        placeholder={`第 ${index + 1} 项说明`}
                        value={line.description}
                        onChange={(e) =>
                          setExpenseForm((p) => ({
                            ...p,
                            items: p.items.map((it) =>
                              it.key === line.key ? { ...it, description: e.target.value } : it,
                            ),
                          }))
                        }
                      />
                    </div>
                    <div className="hidden justify-end sm:col-span-1 sm:flex">
                      <Button
                        type="button"
                        size="icon-xs"
                        variant="ghost"
                        disabled={expenseForm.items.length <= 1}
                        onClick={() =>
                          setExpenseForm((p) => ({
                            ...p,
                            items: p.items.filter((it) => it.key !== line.key),
                          }))
                        }
                        title="删除明细行"
                      >
                        <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">发票与报销凭证（支持手机拍照上传）</label>
              <UnifiedFileUploader
                bizType="EXPENSE_CLAIM"
                bizId={expenseForm.claimId ?? undefined}
                accept="image/*,.pdf"
                maxCount={8}
                value={expenseVouchers}
                onChange={(files) => {
                  setExpenseVouchers(files);
                  if (files.length > 0 && !expenseForm.remark.includes('已附凭证')) {
                    const summary = `已附凭证 ${files.length} 份（${files.map((f) => f.fileName).join('、')}）`;
                    setExpenseForm((p) => ({
                      ...p,
                      remark: p.remark.trim() ? `${p.remark.trim()}；${summary}` : summary,
                    }));
                  }
                }}
              />
            </div>

            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">备注说明</label>
              <Textarea
                value={expenseForm.remark}
                onChange={(e) => setExpenseForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="补充发票张数、超标说明等"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setExpenseDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveExpenseMutation.isPending}
              onClick={() => {
                if (!expenseForm.title.trim()) {
                  toast.warning('请填写报销标题');
                  return;
                }
                const hasInvalidLine = expenseForm.items.some(
                  (item) => !item.amount || Number(item.amount) <= 0,
                );
                if (expenseForm.items.length === 0 || hasInvalidLine) {
                  toast.warning('每条报销明细均须填写大于 0 的金额');
                  return;
                }
                saveExpenseMutation.mutate(expenseForm);
              }}
            >
              保存报销单
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑付款申请弹窗 */}
      <Dialog open={paymentDialogOpen} onOpenChange={setPaymentDialogOpen}>
        <DialogContent className="w-[580px]">
          <DialogHeader>
            <DialogTitle>{paymentForm.paymentId ? '编辑付款申请' : '新建付款申请'}</DialogTitle>
            <DialogDescription>填写收款账户、付款金额及关联业务单据</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">付款标题 *</label>
              <Input
                value={paymentForm.title}
                onChange={(e) => setPaymentForm((p) => ({ ...p, title: e.target.value }))}
                placeholder="例如：Q2云主机托管服务费结算"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">收款方名称 *</label>
              <Input
                value={paymentForm.payeeName}
                onChange={(e) => setPaymentForm((p) => ({ ...p, payeeName: e.target.value }))}
                placeholder="收款公司全称或个人姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">开户银行</label>
              <Input
                value={paymentForm.payeeBank}
                onChange={(e) => setPaymentForm((p) => ({ ...p, payeeBank: e.target.value }))}
                placeholder="例如：招商银行北京分行"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">收款账号</label>
              <Input
                value={paymentForm.payeeAccount}
                onChange={(e) => setPaymentForm((p) => ({ ...p, payeeAccount: e.target.value }))}
                placeholder="对公银行账号"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">付款金额 *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={paymentForm.amount}
                onChange={(e) => setPaymentForm((p) => ({ ...p, amount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">币种</label>
              <Select
                value={paymentForm.currency}
                onValueChange={(v) => setPaymentForm((p) => ({ ...p, currency: String(v ?? 'CNY') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CURRENCY_OPTIONS, String(val ?? 'CNY'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CURRENCY_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">期望付款日期</label>
              <Input
                type="date"
                value={paymentForm.paymentDate}
                onChange={(e) => setPaymentForm((p) => ({ ...p, paymentDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">关联合同</label>
              <BusinessEntityPicker
                entityType="contract"
                placeholder="选择关联合同（可选）"
                value={paymentForm.contractId ? Number(paymentForm.contractId) : undefined}
                onChange={(id) => setPaymentForm((p) => ({ ...p, contractId: id ? String(id) : '' }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">关联预算计划</label>
              <BusinessEntityPicker
                entityType="budget"
                placeholder="选择关联预算计划（可选）"
                value={paymentForm.budgetPlanId ? Number(paymentForm.budgetPlanId) : undefined}
                onChange={(id) => setPaymentForm((p) => ({ ...p, budgetPlanId: id ? String(id) : '' }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">付款事由 / 备注</label>
              <Textarea
                value={paymentForm.remark}
                onChange={(e) => setPaymentForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写付款条款依据或开票状态"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setPaymentDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={savePaymentMutation.isPending}
              onClick={() => {
                if (!paymentForm.title.trim() || !paymentForm.payeeName.trim()) {
                  toast.warning('请填写付款标题和收款方名称');
                  return;
                }
                if (!paymentForm.amount || Number(paymentForm.amount) <= 0) {
                  toast.warning('请填写大于 0 的付款金额');
                  return;
                }
                savePaymentMutation.mutate(paymentForm);
              }}
            >
              保存付款申请
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑差旅费用标准弹窗 */}
      <Dialog open={stdDialogOpen} onOpenChange={setStdDialogOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>{stdForm.id ? '编辑差旅费用标准' : '新增差旅费用标准'}</DialogTitle>
            <DialogDescription>按费用科目、城市等级与职级配置费用上限及超标管控模式</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">标准编码</label>
              <Input
                value={stdForm.standardCode}
                onChange={(e) => setStdForm((p) => ({ ...p, standardCode: e.target.value }))}
                placeholder="例如：STD-HOTEL-T1"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">标准名称 *</label>
              <Input
                value={stdForm.standardName}
                onChange={(e) => setStdForm((p) => ({ ...p, standardName: e.target.value }))}
                placeholder="例如：一线城市普通员工住宿标准"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">费用类型</label>
              <Select
                value={stdForm.expenseType}
                onValueChange={(v) => setStdForm((p) => ({ ...p, expenseType: String(v ?? 'HOTEL') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(EXPENSE_TYPE_OPTIONS, String(val ?? 'HOTEL'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {EXPENSE_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">城市等级</label>
              <Select
                value={stdForm.cityTier}
                onValueChange={(v) => setStdForm((p) => ({ ...p, cityTier: String(v ?? 'TIER_1') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CITY_TIER_OPTIONS, String(val ?? 'TIER_1'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CITY_TIER_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">适用职级</label>
              <Select
                value={stdForm.positionLevel}
                onValueChange={(v) =>
                  setStdForm((p) => ({ ...p, positionLevel: String(v ?? 'STAFF') }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(POSITION_LEVEL_OPTIONS, String(val ?? 'STAFF'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {POSITION_LEVEL_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">计费单位</label>
              <Select
                value={stdForm.unit}
                onValueChange={(v) => setStdForm((p) => ({ ...p, unit: String(v ?? 'DAY') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(UNIT_OPTIONS, String(val ?? 'DAY'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {UNIT_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">限额上限 (元) *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={stdForm.maxAmount}
                onChange={(e) => setStdForm((p) => ({ ...p, maxAmount: e.target.value }))}
                placeholder="例如：600"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">超标管控方式</label>
              <Select
                value={stdForm.controlMode}
                onValueChange={(v) => setStdForm((p) => ({ ...p, controlMode: String(v ?? 'WARN') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(STD_CONTROL_OPTIONS, String(val ?? 'WARN'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {STD_CONTROL_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">启用状态</label>
              <Select
                value={stdForm.status}
                onValueChange={(v) => setStdForm((p) => ({ ...p, status: String(v ?? 'ACTIVE') }))}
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
              <label className="text-xs font-medium text-foreground">规则说明</label>
              <Textarea
                value={stdForm.remark}
                onChange={(e) => setStdForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="说明旺季浮动、拼房政策或特殊豁免条件"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setStdDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveStandardMutation.isPending}
              onClick={() => {
                if (!stdForm.standardName.trim()) {
                  toast.warning('请填写标准名称');
                  return;
                }
                if (!stdForm.maxAmount || Number(stdForm.maxAmount) <= 0) {
                  toast.warning('请填写大于 0 的限额上限');
                  return;
                }
                saveStandardMutation.mutate(stdForm);
              }}
            >
              保存标准
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog
        open={confirmPaidTarget !== null}
        onOpenChange={(open) => {
          if (!open) setConfirmPaidTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>确认付款打款</DialogTitle>
            <DialogDescription>
              付款单 {confirmPaidTarget?.paymentNo || `#${confirmPaidTarget?.paymentId}`} · {formatMoney(confirmPaidTarget?.amount)}
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">银行回单流水号</label>
              <Input
                value={bankSerialInput}
                onChange={(e) => setBankSerialInput(e.target.value)}
                placeholder="例如：CMB2027010200001888（选填）"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setConfirmPaidTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={confirmPaidPaymentMutation.isPending}
              onClick={() => {
                if (!confirmPaidTarget) return;
                confirmPaidPaymentMutation.mutate({
                  id: confirmPaidTarget.paymentId,
                  bankSerialNo: bankSerialInput.trim() || undefined,
                });
              }}
            >
              确认已打款
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <PrintPreviewModal
        open={printClaimId !== null}
        onOpenChange={(open) => {
          if (!open) setPrintClaimId(null);
        }}
        bizType="EXPENSE_CLAIM"
        bizId={printClaimId ?? undefined}
        title="报销单套打预览"
      />
    </div>
  );
}
