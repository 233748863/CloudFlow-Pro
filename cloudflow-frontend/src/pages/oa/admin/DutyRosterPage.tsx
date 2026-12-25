import * as React from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconArrowsExchange,
  IconCalendar,
  IconChevronLeft,
  IconChevronRight,
  IconEdit,
  IconLayoutGrid,
  IconList,
  IconLogin,
  IconLogout,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconShieldExclamation,
  IconTrash,
  IconUserCheck,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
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
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  getStatusMeta,
  oaRiskApi,
  type BadgeTone as OaBadgeTone,
  type RiskAlertVO,
  type StatusMeta,
} from '@/services/oa/common';
import { oaDutyApi, type DutyScheduleVO } from '@/services/oa/admin';

type DutyTabKey = 'roster' | 'risk';
type RosterViewMode = 'calendar' | 'list';

const WEEKDAY_HEADERS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

const SHIFT_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'DAY', label: '白班' },
  { value: 'NIGHT', label: '夜班' },
  { value: 'FULL', label: '全天班' },
];

const DUTY_STATUS_META: Record<string, StatusMeta> = {
  SCHEDULED: { label: '已排班', tone: 'info' },
  CHECKED_IN: { label: '值班中', tone: 'brand' },
  COMPLETED: { label: '已完成', tone: 'success' },
  SWAPPED: { label: '已换班', tone: 'warning' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
};

const DUTY_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部状态' },
  { value: 'SCHEDULED', label: '已排班' },
  { value: 'CHECKED_IN', label: '值班中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'SWAPPED', label: '已换班' },
  { value: 'CANCELLED', label: '已取消' },
];

const RISK_LEVEL_META: Record<string, { label: string; tone: BadgeTone }> = {
  HIGH: { label: '高危', tone: 'danger' },
  MEDIUM: { label: '中危', tone: 'warning' },
  LOW: { label: '低危', tone: 'info' },
};

const RISK_STATUS_META: Record<string, StatusMeta> = {
  OPEN: { label: '待处理', tone: 'danger' },
  HANDLING: { label: '处理中', tone: 'warning' },
  CLOSED: { label: '已关闭', tone: 'success' },
  IGNORED: { label: '已忽略', tone: 'neutral' },
};

const RISK_LEVEL_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部等级' },
  { value: 'HIGH', label: '高危' },
  { value: 'MEDIUM', label: '中危' },
  { value: 'LOW', label: '低危' },
];

const RISK_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部状态' },
  { value: 'OPEN', label: '待处理' },
  { value: 'HANDLING', label: '处理中' },
  { value: 'CLOSED', label: '已关闭' },
  { value: 'IGNORED', label: '已忽略' },
];

const RISK_BUSINESS_TYPE_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'CONTRACT', label: '合同履约' },
  { value: 'SEAL', label: '印章证照' },
  { value: 'VEHICLE', label: '车辆管理' },
  { value: 'VISITOR', label: '访客安保' },
  { value: 'DUTY', label: '值班巡检' },
  { value: 'ADMIN', label: '综合行政' },
];

function toUiTone(tone: OaBadgeTone): BadgeTone {
  return tone === 'brand' ? 'purple' : tone;
}

function shiftLabel(shift?: string): string {
  const key = (shift || '').toUpperCase();
  if (key === 'DAY') return '白班';
  if (key === 'NIGHT') return '夜班';
  if (key === 'FULL') return '全天班';
  return shift || '常规班';
}

function pad2(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

function buildMonthGrid(year: number, month: number) {
  const firstDay = new Date(year, month - 1, 1);
  const daysInMonth = new Date(year, month, 0).getDate();
  const startWeekday = (firstDay.getDay() + 6) % 7; // Mon = 0 .. Sun = 6

  const cells: Array<{ dateStr: string | null; dayNum: number | null }> = [];
  for (let i = 0; i < startWeekday; i += 1) {
    cells.push({ dateStr: null, dayNum: null });
  }
  for (let d = 1; d <= daysInMonth; d += 1) {
    cells.push({
      dateStr: `${year}-${pad2(month)}-${pad2(d)}`,
      dayNum: d,
    });
  }
  while (cells.length % 7 !== 0) {
    cells.push({ dateStr: null, dayNum: null });
  }
  return cells;
}

interface DutyFormState {
  scheduleId?: number;
  dutyDate: string;
  shiftType: string;
  deptName: string;
  userId: string;
  userName: string;
  backupUserId: string;
  backupUserName: string;
  remark: string;
}

interface RiskManualFormState {
  businessType: string;
  businessId: string;
  riskCode: string;
  riskName: string;
  riskLevel: string;
  riskSource: string;
  ownerName: string;
  handleRemark: string;
}

export default function DutyRosterPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();

  const now = React.useMemo(() => new Date(), []);
  const todayStr = React.useMemo(
    () => `${now.getFullYear()}-${pad2(now.getMonth() + 1)}-${pad2(now.getDate())}`,
    [now],
  );

  const [tab, setTab] = React.useState<DutyTabKey>(() =>
    searchParams.get('tab') === 'risk' ? 'risk' : 'roster',
  );

  React.useEffect(() => {
    const param = searchParams.get('tab');
    if (param === 'risk' || param === 'roster') {
      setTab(param);
    }
  }, [searchParams]);

  const handleTabChange = (next: string) => {
    const normalized: DutyTabKey = next === 'risk' ? 'risk' : 'roster';
    setTab(normalized);
    const params = new URLSearchParams(searchParams);
    params.set('tab', normalized);
    setSearchParams(params, { replace: true });
  };

  // ==================== Tab 1: 值班排班管理 ====================
  const [year, setYear] = React.useState<number>(now.getFullYear());
  const [month, setMonth] = React.useState<number>(now.getMonth() + 1);
  const [rosterView, setRosterView] = React.useState<RosterViewMode>('calendar');
  const [dutyStatusFilter, setDutyStatusFilter] = React.useState<string>('ALL');
  const [dutyPageNum, setDutyPageNum] = React.useState<number>(1);
  const [dutyPageSize] = React.useState<number>(15);

  const shiftMonth = (delta: number) => {
    const d = new Date(year, month - 1 + delta, 1);
    setYear(d.getFullYear());
    setMonth(d.getMonth() + 1);
  };

  const resetToCurrentMonth = () => {
    setYear(now.getFullYear());
    setMonth(now.getMonth() + 1);
  };

  const calendarQuery = useQuery({
    queryKey: ['oa', 'duty', 'calendar', year, month],
    queryFn: () => oaDutyApi.calendar(year, month),
    enabled: tab === 'roster' && rosterView === 'calendar',
  });

  const dutyListQuery = useQuery({
    queryKey: ['oa', 'duty', 'list', dutyStatusFilter, dutyPageNum, dutyPageSize],
    queryFn: () =>
      oaDutyApi.list({
        status: dutyStatusFilter === 'ALL' ? undefined : dutyStatusFilter,
        pageNum: dutyPageNum,
        pageSize: dutyPageSize,
      }),
    enabled: tab === 'roster' && rosterView === 'list',
    placeholderData: (prev) => prev,
  });

  const monthCells = React.useMemo(() => buildMonthGrid(year, month), [year, month]);

  const calendarByDate = React.useMemo(() => {
    const list: DutyScheduleVO[] = Array.isArray(calendarQuery.data) ? calendarQuery.data : [];
    const map = new Map<string, DutyScheduleVO[]>();
    for (const item of list) {
      if (
        dutyStatusFilter !== 'ALL' &&
        (item.status || '').toUpperCase() !== dutyStatusFilter
      ) {
        continue;
      }
      const key = (item.dutyDate || '').slice(0, 10);
      const bucket = map.get(key) ?? [];
      bucket.push(item);
      map.set(key, bucket);
    }
    return map;
  }, [calendarQuery.data, dutyStatusFilter]);

  const [selectedDuty, setSelectedDuty] = React.useState<DutyScheduleVO | null>(null);

  // 新增/编辑值班排班弹窗
  const [dutyDialogOpen, setDutyDialogOpen] = React.useState(false);
  const [dutyForm, setDutyForm] = React.useState<DutyFormState>({
    dutyDate: todayStr,
    shiftType: 'DAY',
    deptName: '',
    userId: '',
    userName: '',
    backupUserId: '',
    backupUserName: '',
    remark: '',
  });

  const openCreateDuty = (presetDate?: string) => {
    setDutyForm({
      dutyDate: presetDate || todayStr,
      shiftType: 'DAY',
      deptName: '',
      userId: '',
      userName: '',
      backupUserId: '',
      backupUserName: '',
      remark: '',
    });
    setDutyDialogOpen(true);
  };

  const openEditDuty = (row: DutyScheduleVO) => {
    setDutyForm({
      scheduleId: row.scheduleId,
      dutyDate: (row.dutyDate || todayStr).slice(0, 10),
      shiftType: (row.shiftType || 'DAY').toUpperCase(),
      deptName: row.deptName || '',
      userId: row.userId ? String(row.userId) : '',
      userName: row.userName || '',
      backupUserId: row.backupUserId ? String(row.backupUserId) : '',
      backupUserName: row.backupUserName || '',
      remark: row.remark || '',
    });
    setDutyDialogOpen(true);
  };

  const saveDutyMutation = useMutation({
    mutationFn: () => {
      if (!dutyForm.dutyDate) throw new Error('请选择值班日期');
      if (!dutyForm.userName.trim()) throw new Error('请输入值班人姓名');
      const payload: Partial<DutyScheduleVO> = {
        scheduleId: dutyForm.scheduleId,
        dutyDate: dutyForm.dutyDate,
        shiftType: dutyForm.shiftType,
        deptName: dutyForm.deptName.trim() || undefined,
        userId: dutyForm.userId ? Number(dutyForm.userId) : undefined,
        userName: dutyForm.userName.trim(),
        backupUserId: dutyForm.backupUserId ? Number(dutyForm.backupUserId) : undefined,
        backupUserName: dutyForm.backupUserName.trim() || undefined,
        remark: dutyForm.remark.trim() || undefined,
      };
      return dutyForm.scheduleId ? oaDutyApi.update(payload) : oaDutyApi.create(payload);
    },
    onSuccess: () => {
      toast.success(dutyForm.scheduleId ? '值班排班已更新' : '值班排班已创建');
      setDutyDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存值班排班失败')),
  });

  const dutyCheckInMutation = useMutation({
    mutationFn: (id: number) => oaDutyApi.checkIn(id),
    onSuccess: () => {
      toast.success('值班签到成功');
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '值班签到失败')),
  });

  const dutyCheckOutMutation = useMutation({
    mutationFn: (id: number) => oaDutyApi.checkOut(id),
    onSuccess: () => {
      toast.success('值班签退成功');
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '值班签退失败')),
  });

  const [deleteDutyTarget, setDeleteDutyTarget] = React.useState<DutyScheduleVO | null>(null);
  const deleteDutyMutation = useMutation({
    mutationFn: (id: number) => oaDutyApi.remove([id]),
    onSuccess: () => {
      toast.success('排班已删除');
      setDeleteDutyTarget(null);
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除排班失败')),
  });

  // 换班申请弹窗
  const [swapTarget, setSwapTarget] = React.useState<DutyScheduleVO | null>(null);
  const [swapForm, setSwapForm] = React.useState({
    backupUserId: '',
    backupUserName: '',
    reason: '',
  });

  const openSwapDialog = (row: DutyScheduleVO) => {
    setSwapTarget(row);
    setSwapForm({
      backupUserId: row.backupUserId ? String(row.backupUserId) : '',
      backupUserName: row.backupUserName || '',
      reason: '',
    });
  };

  const swapDutyMutation = useMutation({
    mutationFn: () => {
      if (!swapTarget) throw new Error('未选择排班记录');
      const uid = Number(swapForm.backupUserId);
      if (!Number.isFinite(uid) || uid <= 0) throw new Error('请输入有效的替班人用户 ID');
      if (!swapForm.backupUserName.trim()) throw new Error('请输入替班人姓名');
      return oaDutyApi.swap(swapTarget.scheduleId, {
        backupUserId: uid,
        backupUserName: swapForm.backupUserName.trim(),
        reason: swapForm.reason.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('换班操作已完成');
      setSwapTarget(null);
      setSelectedDuty(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'duty'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '换班申请失败')),
  });

  // ==================== Tab 2: 行政风控预警 ====================
  const [riskKeywordInput, setRiskKeywordInput] = React.useState('');
  const [riskKeyword, setRiskKeyword] = React.useState('');
  const [riskLevelFilter, setRiskLevelFilter] = React.useState('ALL');
  const [riskStatusFilter, setRiskStatusFilter] = React.useState('ALL');
  const [riskPageNum, setRiskPageNum] = React.useState(1);
  const [riskPageSize] = React.useState(15);

  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setRiskKeyword(riskKeywordInput.trim());
      setRiskPageNum(1);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [riskKeywordInput]);

  const riskStatsQuery = useQuery({
    queryKey: ['oa', 'risk', 'stats'],
    queryFn: () => oaRiskApi.stats(),
    enabled: tab === 'risk',
  });

  const riskListQuery = useQuery({
    queryKey: ['oa', 'risk', 'list', riskKeyword, riskLevelFilter, riskStatusFilter, riskPageNum, riskPageSize],
    queryFn: () =>
      oaRiskApi.list({
        riskName: riskKeyword || undefined,
        riskLevel: riskLevelFilter === 'ALL' ? undefined : riskLevelFilter,
        riskStatus: riskStatusFilter === 'ALL' ? undefined : riskStatusFilter,
        pageNum: riskPageNum,
        pageSize: riskPageSize,
      }),
    enabled: tab === 'risk',
    placeholderData: (prev) => prev,
  });

  const [selectedRisk, setSelectedRisk] = React.useState<RiskAlertVO | null>(null);

  // 人工登记风险弹窗
  const [riskCreateOpen, setRiskCreateOpen] = React.useState(false);
  const [riskForm, setRiskForm] = React.useState<RiskManualFormState>({
    businessType: 'ADMIN',
    businessId: '',
    riskCode: '',
    riskName: '',
    riskLevel: 'MEDIUM',
    riskSource: 'MANUAL',
    ownerName: '',
    handleRemark: '',
  });

  const createRiskMutation = useMutation({
    mutationFn: () => {
      if (!riskForm.riskName.trim()) throw new Error('请输入风险预警名称');
      const payload: Partial<RiskAlertVO> = {
        businessType: riskForm.businessType,
        businessId: riskForm.businessId ? Number(riskForm.businessId) : undefined,
        riskCode: riskForm.riskCode.trim() || `MANUAL_${Date.now()}`,
        riskName: riskForm.riskName.trim(),
        riskLevel: riskForm.riskLevel,
        riskSource: riskForm.riskSource || 'MANUAL',
        ownerName: riskForm.ownerName.trim() || undefined,
        handleRemark: riskForm.handleRemark.trim() || undefined,
      };
      return oaRiskApi.createManual(payload);
    },
    onSuccess: () => {
      toast.success('人工风险预警已登记');
      setRiskCreateOpen(false);
      setRiskForm({
        businessType: 'ADMIN',
        businessId: '',
        riskCode: '',
        riskName: '',
        riskLevel: 'MEDIUM',
        riskSource: 'MANUAL',
        ownerName: '',
        handleRemark: '',
      });
      void queryClient.invalidateQueries({ queryKey: ['oa', 'risk'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记风险预警失败')),
  });

  // 指派责任人弹窗
  const [assignRiskTarget, setAssignRiskTarget] = React.useState<RiskAlertVO | null>(null);
  const [assignForm, setAssignForm] = React.useState({
    ownerId: '',
    ownerName: '',
    remark: '',
  });

  const assignRiskMutation = useMutation({
    mutationFn: () => {
      if (!assignRiskTarget) throw new Error('未选择预警');
      const uid = Number(assignForm.ownerId);
      if (!Number.isFinite(uid) || uid <= 0) throw new Error('请输入有效的责任人用户 ID');
      return oaRiskApi.assign(assignRiskTarget.id, {
        ownerId: uid,
        ownerName: assignForm.ownerName.trim() || undefined,
        remark: assignForm.remark.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('风险责任人已指派');
      setAssignRiskTarget(null);
      setSelectedRisk(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'risk'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '指派责任人失败')),
  });

  // 更新风险状态弹窗
  const [statusRiskTarget, setStatusRiskTarget] = React.useState<RiskAlertVO | null>(null);
  const [statusForm, setStatusForm] = React.useState({
    riskStatus: 'HANDLING',
    handleRemark: '',
  });

  const updateRiskStatusMutation = useMutation({
    mutationFn: () => {
      if (!statusRiskTarget) throw new Error('未选择预警');
      return oaRiskApi.updateStatus(statusRiskTarget.id, {
        riskStatus: statusForm.riskStatus,
        handleRemark: statusForm.handleRemark.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('预警处理状态已更新');
      setStatusRiskTarget(null);
      setSelectedRisk(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'risk'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新风险状态失败')),
  });

  // ==================== 表格列定义 ====================
  const dutyColumns: DataTableColumn<DutyScheduleVO>[] = [
    {
      key: 'dutyDate',
      title: '值班日期',
      width: 120,
      render: (row) => (
        <span className="font-medium tabular-nums text-foreground">
          {(row.dutyDate || '-').slice(0, 10)}
        </span>
      ),
    },
    {
      key: 'shiftType',
      title: '班次',
      width: 90,
      render: (row) => <Badge tone="info">{shiftLabel(row.shiftType)}</Badge>,
    },
    {
      key: 'deptName',
      title: '部门',
      width: 140,
      render: (row) => <span className="text-xs text-foreground">{row.deptName || '-'}</span>,
    },
    {
      key: 'userName',
      title: '值班人 / 替班人',
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">{row.userName || '-'}</div>
          {row.backupUserName ? (
            <div className="text-muted-foreground">替班：{row.backupUserName}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'checkTimes',
      title: '签到 / 签退',
      width: 170,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>签入：{row.checkInTime ? row.checkInTime.slice(11, 16) : '-'}</div>
          <div>签退：{row.checkOutTime ? row.checkOutTime.slice(11, 16) : '-'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const st = getStatusMeta(row.status || 'SCHEDULED', DUTY_STATUS_META);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 260,
      align: 'right',
      render: (row) => {
        const st = (row.status || 'SCHEDULED').toUpperCase();
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="xs" onClick={() => openEditDuty(row)}>
              编辑
            </Button>
            {st === 'SCHEDULED' || st === 'SWAPPED' ? (
              <Button
                variant="outline"
                size="xs"
                disabled={dutyCheckInMutation.isPending}
                onClick={() => dutyCheckInMutation.mutate(row.scheduleId)}
              >
                签到
              </Button>
            ) : null}
            {st === 'CHECKED_IN' ? (
              <Button
                variant="outline"
                size="xs"
                disabled={dutyCheckOutMutation.isPending}
                onClick={() => dutyCheckOutMutation.mutate(row.scheduleId)}
              >
                签退
              </Button>
            ) : null}
            {st !== 'COMPLETED' && st !== 'CANCELLED' ? (
              <Button variant="ghost" size="xs" onClick={() => openSwapDialog(row)}>
                换班
              </Button>
            ) : null}
            <Button
              variant="ghost"
              size="icon-xs"
              className="text-destructive hover:text-destructive"
              onClick={() => setDeleteDutyTarget(row)}
            >
              <IconTrash className="size-3.5" stroke={1.75} />
            </Button>
          </div>
        );
      },
    },
  ];

  const riskColumns: DataTableColumn<RiskAlertVO>[] = [
    {
      key: 'riskName',
      title: '风险预警',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.riskName || '-'}</div>
          <div className="mt-0.5 truncate font-mono text-xs text-muted-foreground">
            {row.riskCode || `#${row.id}`}
            {row.riskSource ? ` · ${row.riskSource}` : ''}
          </div>
        </div>
      ),
    },
    {
      key: 'business',
      title: '业务归属',
      width: 135,
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">
            {RISK_BUSINESS_TYPE_OPTIONS.find((b) => b.value === row.businessType)?.label ||
              row.businessType ||
              '-'}
          </div>
          {row.businessId ? (
            <div className="font-mono text-muted-foreground">ID: {row.businessId}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'riskLevel',
      title: '等级',
      width: 84,
      render: (row) => {
        const meta = RISK_LEVEL_META[(row.riskLevel || 'MEDIUM').toUpperCase()] ?? {
          label: row.riskLevel || '-',
          tone: 'neutral' as BadgeTone,
        };
        return <Badge tone={meta.tone}>{meta.label}</Badge>;
      },
    },
    {
      key: 'ownerName',
      title: '责任人',
      width: 110,
      render: (row) => (
        <span className="text-xs text-foreground">{row.ownerName || '未指派'}</span>
      ),
    },
    {
      key: 'detectedTime',
      title: '发现时间',
      width: 150,
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">
          {row.detectedTime?.slice(0, 16) || '-'}
        </span>
      ),
    },
    {
      key: 'riskStatus',
      title: '处置状态',
      width: 96,
      render: (row) => {
        const st = getStatusMeta(row.riskStatus || 'OPEN', RISK_STATUS_META);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 195,
      align: 'right',
      render: (row) => (
        <div
          className="flex items-center justify-end gap-1"
          onClick={(e) => e.stopPropagation()}
        >
          <Button variant="ghost" size="xs" onClick={() => setSelectedRisk(row)}>
            详情
          </Button>
          <Button
            variant="outline"
            size="xs"
            onClick={() => {
              setAssignRiskTarget(row);
              setAssignForm({
                ownerId: row.ownerId ? String(row.ownerId) : '',
                ownerName: row.ownerName || '',
                remark: '',
              });
            }}
          >
            指派
          </Button>
          <Button
            variant="outline"
            size="xs"
            onClick={() => {
              setStatusRiskTarget(row);
              setStatusForm({
                riskStatus: (row.riskStatus || 'OPEN').toUpperCase() === 'OPEN' ? 'HANDLING' : 'CLOSED',
                handleRemark: row.handleRemark || '',
              });
            }}
          >
            处置
          </Button>
        </div>
      ),
    },
  ];

  const handleRefresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa', tab === 'roster' ? 'duty' : 'risk'] });
  };

  const stats = riskStatsQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="值班排班与行政风控"
        badge={
          tab === 'roster' ? (
            <Badge tone="info">
              {year}年{pad2(month)}月
            </Badge>
          ) : (
            <Badge tone="danger">高危 {stats?.highCount ?? 0}</Badge>
          )
        }
        actions={
          <>
            <Button variant="outline" size="sm" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {tab === 'roster' ? (
              <Button size="sm" onClick={() => openCreateDuty()}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增排班
              </Button>
            ) : (
              <Button size="sm" onClick={() => setRiskCreateOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                人工登记预警
              </Button>
            )}
          </>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => handleTabChange(String(v))}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="roster">
            <IconCalendar className="size-3.5" stroke={1.75} />
            值班排班管理
          </TabsTrigger>
          <TabsTrigger value="risk">
            <IconShieldExclamation className="size-3.5" stroke={1.75} />
            行政风控预警
          </TabsTrigger>
        </TabsList>

        {/* ==================== Tab 1: 值班排班管理 ==================== */}
        <TabsContent value="roster" className="flex min-h-0 flex-1 flex-col p-4">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="flex items-center gap-1">
                <Button
                  variant="outline"
                  size="icon-sm"
                  onClick={() => shiftMonth(-1)}
                  aria-label="上个月"
                >
                  <IconChevronLeft className="size-4" stroke={1.75} />
                </Button>
                <span className="min-w-24 text-center text-xs font-semibold tabular-nums text-foreground">
                  {year} 年 {pad2(month)} 月
                </span>
                <Button
                  variant="outline"
                  size="icon-sm"
                  onClick={() => shiftMonth(1)}
                  aria-label="下个月"
                >
                  <IconChevronRight className="size-4" stroke={1.75} />
                </Button>
                <Button variant="ghost" size="sm" onClick={resetToCurrentMonth}>
                  本月
                </Button>
              </div>

              <div className="w-36">
                <Select
                  value={dutyStatusFilter}
                  onValueChange={(v) => {
                    setDutyStatusFilter(String(v ?? 'ALL'));
                    setDutyPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {DUTY_STATUS_OPTIONS.find((o) => o.value === dutyStatusFilter)?.label ??
                        '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {DUTY_STATUS_OPTIONS.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>

            <div className="inline-flex items-center rounded-[6px] border border-border bg-muted/40 p-0.5">
              <Button
                variant={rosterView === 'calendar' ? 'default' : 'ghost'}
                size="xs"
                onClick={() => setRosterView('calendar')}
              >
                <IconLayoutGrid className="size-3.5" stroke={1.75} />
                月历视图
              </Button>
              <Button
                variant={rosterView === 'list' ? 'default' : 'ghost'}
                size="xs"
                onClick={() => setRosterView('list')}
              >
                <IconList className="size-3.5" stroke={1.75} />
                排班列表
              </Button>
            </div>
          </div>

          {rosterView === 'calendar' ? (
            <div className="flex min-h-0 flex-1 flex-col overflow-hidden rounded-[8px] border border-border bg-card">
              <div className="grid grid-cols-7 border-b border-border bg-muted/40">
                {WEEKDAY_HEADERS.map((h) => (
                  <div
                    key={h}
                    className="px-2 py-2 text-center text-xs font-semibold text-muted-foreground"
                  >
                    {h}
                  </div>
                ))}
              </div>

              <div className="grid min-h-0 flex-1 auto-rows-fr grid-cols-7 overflow-y-auto">
                {monthCells.map((cell, idx) => {
                  const items = cell.dateStr ? calendarByDate.get(cell.dateStr) ?? [] : [];
                  const isToday = cell.dateStr === todayStr;
                  return (
                    <div
                      key={cell.dateStr ?? `empty-${idx}`}
                      className={cn(
                        'flex min-h-[108px] flex-col border-r border-b border-border/70 p-1.5',
                        !cell.dateStr && 'bg-muted/20',
                        isToday && 'bg-primary/[0.04]',
                      )}
                    >
                      {cell.dateStr ? (
                        <>
                          <div className="mb-1 flex items-center justify-between">
                            <span
                              className={cn(
                                'inline-flex size-5 items-center justify-center rounded-full text-xs tabular-nums',
                                isToday
                                  ? 'bg-primary font-semibold text-primary-foreground'
                                  : 'font-medium text-foreground',
                              )}
                            >
                              {cell.dayNum}
                            </span>
                            <button
                              type="button"
                              onClick={() => openCreateDuty(cell.dateStr!)}
                              className="inline-flex size-5 cursor-pointer items-center justify-center rounded text-muted-foreground opacity-60 transition-opacity hover:bg-muted hover:text-foreground hover:opacity-100"
                              aria-label={`在 ${cell.dateStr} 新增排班`}
                            >
                              <IconPlus className="size-3" stroke={2} />
                            </button>
                          </div>

                          <div className="space-y-1 overflow-y-auto">
                            {items.map((item) => {
                              const st = getStatusMeta(
                                item.status || 'SCHEDULED',
                                DUTY_STATUS_META,
                              );
                              return (
                                <button
                                  key={item.scheduleId}
                                  type="button"
                                  onClick={() => setSelectedDuty(item)}
                                  className="w-full cursor-pointer rounded-[5px] border border-border bg-muted/35 px-1.5 py-1 text-left transition-colors hover:border-primary/40 hover:bg-muted/70"
                                >
                                  <div className="flex items-center justify-between gap-1">
                                    <span className="truncate text-[11px] font-semibold text-foreground">
                                      {item.userName || '待定'}
                                    </span>
                                    <Badge tone={toUiTone(st.tone)}>{shiftLabel(item.shiftType)}</Badge>
                                  </div>
                                  {item.deptName ? (
                                    <div className="truncate text-[10px] text-muted-foreground">
                                      {item.deptName}
                                    </div>
                                  ) : null}
                                </button>
                              );
                            })}
                          </div>
                        </>
                      ) : null}
                    </div>
                  );
                })}
              </div>
            </div>
          ) : (
            <DataTablePro
              columns={dutyColumns}
              data={dutyListQuery.data?.items ?? []}
              rowKey={(row) => row.scheduleId}
              loading={dutyListQuery.isLoading}
              pageNum={dutyPageNum}
              pageSize={dutyPageSize}
              total={dutyListQuery.data?.total ?? 0}
              onPageChange={setDutyPageNum}
              onRowClick={(row) => setSelectedDuty(row)}
              activeRowKey={selectedDuty?.scheduleId ?? null}
              emptyTitle="暂无值班排班"
              emptyDescription="点击右上角“新增排班”安排值班人员"
              className="min-h-0 flex-1"
            />
          )}
        </TabsContent>

        {/* ==================== Tab 2: 行政风控预警 ==================== */}
        <TabsContent value="risk" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="grid shrink-0 grid-cols-2 gap-3 sm:grid-cols-5">
            <Card>
              <CardContent className="py-3">
                <div className="text-xs text-muted-foreground">预警总数</div>
                <div className="mt-1 text-xl font-semibold tabular-nums text-foreground">
                  {stats?.total ?? 0}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="py-3">
                <div className="text-xs text-muted-foreground">待处理</div>
                <div className="mt-1 text-xl font-semibold tabular-nums text-destructive">
                  {stats?.openCount ?? 0}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="py-3">
                <div className="text-xs text-muted-foreground">处理中</div>
                <div className="mt-1 text-xl font-semibold tabular-nums text-primary">
                  {stats?.handlingCount ?? 0}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="py-3">
                <div className="text-xs text-muted-foreground">高危预警</div>
                <div className="mt-1 text-xl font-semibold tabular-nums text-destructive">
                  {stats?.highCount ?? 0}
                </div>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="py-3">
                <div className="text-xs text-muted-foreground">已关闭</div>
                <div className="mt-1 text-xl font-semibold tabular-nums text-foreground">
                  {stats?.closedCount ?? 0}
                </div>
              </CardContent>
            </Card>
          </div>

          <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-64">
                <IconSearch
                  className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  placeholder="搜索预警名称或编码..."
                  value={riskKeywordInput}
                  onChange={(e) => setRiskKeywordInput(e.target.value)}
                  className="pl-8"
                />
              </div>

              <div className="w-32">
                <Select
                  value={riskLevelFilter}
                  onValueChange={(v) => {
                    setRiskLevelFilter(String(v ?? 'ALL'));
                    setRiskPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {RISK_LEVEL_OPTIONS.find((o) => o.value === riskLevelFilter)?.label ??
                        '全部等级'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {RISK_LEVEL_OPTIONS.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="w-32">
                <Select
                  value={riskStatusFilter}
                  onValueChange={(v) => {
                    setRiskStatusFilter(String(v ?? 'ALL'));
                    setRiskPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {RISK_STATUS_OPTIONS.find((o) => o.value === riskStatusFilter)?.label ??
                        '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {RISK_STATUS_OPTIONS.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>

            <div className="text-xs text-muted-foreground">
              共 {riskListQuery.data?.total ?? 0} 条预警记录
            </div>
          </div>

          <DataTablePro
            columns={riskColumns}
            data={riskListQuery.data?.items ?? []}
            rowKey={(row) => row.id}
            loading={riskListQuery.isLoading}
            pageNum={riskPageNum}
            pageSize={riskPageSize}
            total={riskListQuery.data?.total ?? 0}
            onPageChange={setRiskPageNum}
            onRowClick={(row) => setSelectedRisk(row)}
            activeRowKey={selectedRisk?.id ?? null}
            emptyTitle="暂无风控预警"
            emptyDescription="当前行政运行平稳，无待处理风控告警"
            className="min-h-0 flex-1"
          />
        </TabsContent>
      </Tabs>

      {/* ==================== 值班排班详情抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedDuty)}
        onOpenChange={(open) => {
          if (!open) setSelectedDuty(null);
        }}
        title={`${selectedDuty?.dutyDate?.slice(0, 10) || ''} · ${shiftLabel(selectedDuty?.shiftType)}`}
        description={selectedDuty?.deptName || '值班排班详情'}
        size="md"
        headerExtra={
          selectedDuty ? (
            <Badge
              tone={toUiTone(
                getStatusMeta(selectedDuty.status || 'SCHEDULED', DUTY_STATUS_META).tone,
              )}
              dot
            >
              {getStatusMeta(selectedDuty.status || 'SCHEDULED', DUTY_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          selectedDuty ? (
            <div className="flex w-full flex-wrap items-center justify-between gap-2">
              <Button
                variant="ghost"
                size="sm"
                className="text-destructive hover:text-destructive"
                onClick={() => setDeleteDutyTarget(selectedDuty)}
              >
                <IconTrash className="size-3.5" stroke={1.75} />
                删除
              </Button>
              <div className="flex flex-wrap items-center gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    const target = selectedDuty;
                    setSelectedDuty(null);
                    openEditDuty(target);
                  }}
                >
                  <IconEdit className="size-3.5" stroke={1.75} />
                  编辑
                </Button>
                {(selectedDuty.status || 'SCHEDULED').toUpperCase() !== 'COMPLETED' &&
                (selectedDuty.status || 'SCHEDULED').toUpperCase() !== 'CANCELLED' ? (
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => openSwapDialog(selectedDuty)}
                  >
                    <IconArrowsExchange className="size-3.5" stroke={1.75} />
                    申请换班
                  </Button>
                ) : null}
                {['SCHEDULED', 'SWAPPED'].includes(
                  (selectedDuty.status || 'SCHEDULED').toUpperCase(),
                ) ? (
                  <Button
                    size="sm"
                    disabled={dutyCheckInMutation.isPending}
                    onClick={() => dutyCheckInMutation.mutate(selectedDuty.scheduleId)}
                  >
                    <IconLogin className="size-3.5" stroke={1.75} />
                    值班签到
                  </Button>
                ) : null}
                {(selectedDuty.status || '').toUpperCase() === 'CHECKED_IN' ? (
                  <Button
                    size="sm"
                    disabled={dutyCheckOutMutation.isPending}
                    onClick={() => dutyCheckOutMutation.mutate(selectedDuty.scheduleId)}
                  >
                    <IconLogout className="size-3.5" stroke={1.75} />
                    值班签退
                  </Button>
                ) : null}
              </div>
            </div>
          ) : null
        }
      >
        {selectedDuty ? (
          <Card>
            <CardHeader>
              <CardTitle>排班与考勤详情</CardTitle>
            </CardHeader>
            <CardContent className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <div className="text-muted-foreground">值班日期</div>
                <div className="mt-1 font-medium tabular-nums text-foreground">
                  {selectedDuty.dutyDate?.slice(0, 10) || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">班次类型</div>
                <div className="mt-1 font-medium text-foreground">
                  {shiftLabel(selectedDuty.shiftType)}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">主值班人</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedDuty.userName || '-'}
                  {selectedDuty.userId ? ` (#${selectedDuty.userId})` : ''}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">替班人</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedDuty.backupUserName || '未指定'}
                  {selectedDuty.backupUserId ? ` (#${selectedDuty.backupUserId})` : ''}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">所属部门</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedDuty.deptName || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">排班编号</div>
                <div className="mt-1 font-mono text-foreground">#{selectedDuty.scheduleId}</div>
              </div>
              <div>
                <div className="text-muted-foreground">签到时间</div>
                <div className="mt-1 tabular-nums text-foreground">
                  {selectedDuty.checkInTime?.slice(0, 16) || '未签到'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">签退时间</div>
                <div className="mt-1 tabular-nums text-foreground">
                  {selectedDuty.checkOutTime?.slice(0, 16) || '未签退'}
                </div>
              </div>
              <div className="col-span-2">
                <div className="text-muted-foreground">值班说明 / 备注</div>
                <div className="mt-1 whitespace-pre-wrap rounded-[6px] bg-muted/30 p-2.5 text-foreground">
                  {selectedDuty.remark || '暂无备注'}
                </div>
              </div>
            </CardContent>
          </Card>
        ) : null}
      </DetailDrawer>

      {/* ==================== 新增/编辑值班排班弹窗 ==================== */}
      <Dialog open={dutyDialogOpen} onOpenChange={setDutyDialogOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>{dutyForm.scheduleId ? '编辑值班排班' : '新增值班排班'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">值班日期 *</label>
              <Input
                type="date"
                value={dutyForm.dutyDate}
                onChange={(e) => setDutyForm({ ...dutyForm, dutyDate: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">班次 *</label>
              <Select
                value={dutyForm.shiftType}
                onValueChange={(v) => setDutyForm({ ...dutyForm, shiftType: String(v ?? 'DAY') })}
              >
                <SelectTrigger>
                  <SelectValue>
                    {SHIFT_OPTIONS.find((o) => o.value === dutyForm.shiftType)?.label ?? '白班'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {SHIFT_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">值班人姓名 *</label>
              <Input
                placeholder="输入值班人姓名"
                value={dutyForm.userName}
                onChange={(e) => setDutyForm({ ...dutyForm, userName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">值班人 ID（选填）</label>
              <Input
                type="number"
                placeholder="用户ID"
                value={dutyForm.userId}
                onChange={(e) => setDutyForm({ ...dutyForm, userId: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">替班人姓名（选填）</label>
              <Input
                placeholder="备选替班人"
                value={dutyForm.backupUserName}
                onChange={(e) => setDutyForm({ ...dutyForm, backupUserName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">替班人 ID（选填）</label>
              <Input
                type="number"
                placeholder="用户ID"
                value={dutyForm.backupUserId}
                onChange={(e) => setDutyForm({ ...dutyForm, backupUserId: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">值班部门</label>
              <Input
                placeholder="例如：行政保卫部 / 运维中心"
                value={dutyForm.deptName}
                onChange={(e) => setDutyForm({ ...dutyForm, deptName: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">备注</label>
              <Textarea
                rows={2}
                placeholder="填写值班岗位要求或交接事项..."
                value={dutyForm.remark}
                onChange={(e) => setDutyForm({ ...dutyForm, remark: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDutyDialogOpen(false)}>
              取消
            </Button>
            <Button disabled={saveDutyMutation.isPending} onClick={() => saveDutyMutation.mutate()}>
              保存排班
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 换班申请弹窗 ==================== */}
      <Dialog
        open={Boolean(swapTarget)}
        onOpenChange={(open) => {
          if (!open) setSwapTarget(null);
        }}
      >
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>申请值班换班</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="rounded-[6px] bg-muted/30 px-3 py-2 text-muted-foreground">
              原值班：<strong className="text-foreground">{swapTarget?.dutyDate?.slice(0, 10)}</strong>{' '}
              · {shiftLabel(swapTarget?.shiftType)} ·{' '}
              <strong className="text-foreground">{swapTarget?.userName || '-'}</strong>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="font-medium text-foreground">替班人用户 ID *</label>
                <Input
                  type="number"
                  placeholder="例如：102"
                  value={swapForm.backupUserId}
                  onChange={(e) => setSwapForm({ ...swapForm, backupUserId: e.target.value })}
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">替班人姓名 *</label>
                <Input
                  placeholder="输入替班人姓名"
                  value={swapForm.backupUserName}
                  onChange={(e) => setSwapForm({ ...swapForm, backupUserName: e.target.value })}
                />
              </div>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">换班原因</label>
              <Textarea
                rows={3}
                placeholder="填写换班事由与交接说明..."
                value={swapForm.reason}
                onChange={(e) => setSwapForm({ ...swapForm, reason: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSwapTarget(null)}>
              取消
            </Button>
            <Button
              disabled={swapDutyMutation.isPending}
              onClick={() => swapDutyMutation.mutate()}
            >
              确认换班
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 删除排班确认弹窗 ==================== */}
      <Dialog
        open={Boolean(deleteDutyTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteDutyTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>删除值班排班</DialogTitle>
          </DialogHeader>
          <div className="px-5 py-4 text-xs text-muted-foreground">
            确认删除{' '}
            <strong className="text-foreground">
              {deleteDutyTarget?.dutyDate?.slice(0, 10)} ({deleteDutyTarget?.userName})
            </strong>{' '}
            的值班排班记录？
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDeleteDutyTarget(null)}>
              取消
            </Button>
            <Button
              variant="destructive"
              disabled={deleteDutyMutation.isPending}
              onClick={() => deleteDutyTarget && deleteDutyMutation.mutate(deleteDutyTarget.scheduleId)}
            >
              确认删除
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 风控预警详情抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedRisk)}
        onOpenChange={(open) => {
          if (!open) setSelectedRisk(null);
        }}
        title={selectedRisk?.riskName || '风控预警详情'}
        description={selectedRisk?.riskCode || undefined}
        size="md"
        headerExtra={
          selectedRisk ? (
            <div className="flex items-center gap-1.5">
              <Badge
                tone={
                  RISK_LEVEL_META[(selectedRisk.riskLevel || 'MEDIUM').toUpperCase()]?.tone ??
                  'neutral'
                }
              >
                {RISK_LEVEL_META[(selectedRisk.riskLevel || 'MEDIUM').toUpperCase()]?.label ??
                  selectedRisk.riskLevel}
              </Badge>
              <Badge
                tone={toUiTone(
                  getStatusMeta(selectedRisk.riskStatus || 'OPEN', RISK_STATUS_META).tone,
                )}
                dot
              >
                {getStatusMeta(selectedRisk.riskStatus || 'OPEN', RISK_STATUS_META).label}
              </Badge>
            </div>
          ) : null
        }
        footer={
          selectedRisk ? (
            <div className="flex items-center gap-2">
              <Button
                variant="outline"
                size="sm"
                onClick={() => {
                  setAssignRiskTarget(selectedRisk);
                  setAssignForm({
                    ownerId: selectedRisk.ownerId ? String(selectedRisk.ownerId) : '',
                    ownerName: selectedRisk.ownerName || '',
                    remark: '',
                  });
                }}
              >
                <IconUserCheck className="size-3.5" stroke={1.75} />
                指派责任人
              </Button>
              <Button
                size="sm"
                onClick={() => {
                  setStatusRiskTarget(selectedRisk);
                  setStatusForm({
                    riskStatus:
                      (selectedRisk.riskStatus || 'OPEN').toUpperCase() === 'OPEN'
                        ? 'HANDLING'
                        : 'CLOSED',
                    handleRemark: selectedRisk.handleRemark || '',
                  });
                }}
              >
                <IconAlertTriangle className="size-3.5" stroke={1.75} />
                更新处置状态
              </Button>
            </div>
          ) : null
        }
      >
        {selectedRisk ? (
          <Card>
            <CardHeader>
              <CardTitle>风控台账详情</CardTitle>
            </CardHeader>
            <CardContent className="grid grid-cols-2 gap-3 text-xs">
              <div>
                <div className="text-muted-foreground">预警编码</div>
                <div className="mt-1 font-mono font-medium text-foreground">
                  {selectedRisk.riskCode || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">来源渠道</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedRisk.riskSource || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">业务类型</div>
                <div className="mt-1 font-medium text-foreground">
                  {RISK_BUSINESS_TYPE_OPTIONS.find((b) => b.value === selectedRisk.businessType)
                    ?.label ||
                    selectedRisk.businessType ||
                    '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">业务对象 ID</div>
                <div className="mt-1 font-mono text-foreground">
                  {selectedRisk.businessId ?? '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">责任人</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedRisk.ownerName || '未指派'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">处理人</div>
                <div className="mt-1 font-medium text-foreground">
                  {selectedRisk.handlerName || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">发现时间</div>
                <div className="mt-1 tabular-nums text-foreground">
                  {selectedRisk.detectedTime?.slice(0, 16) || '-'}
                </div>
              </div>
              <div>
                <div className="text-muted-foreground">处置时间</div>
                <div className="mt-1 tabular-nums text-foreground">
                  {selectedRisk.handledTime?.slice(0, 16) || '-'}
                </div>
              </div>
              <div className="col-span-2">
                <div className="text-muted-foreground">处置说明</div>
                <div className="mt-1 whitespace-pre-wrap rounded-[6px] bg-muted/30 p-2.5 text-foreground">
                  {selectedRisk.handleRemark || '暂无处置记录'}
                </div>
              </div>
            </CardContent>
          </Card>
        ) : null}
      </DetailDrawer>

      {/* ==================== 人工登记风险预警弹窗 ==================== */}
      <Dialog open={riskCreateOpen} onOpenChange={setRiskCreateOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>人工登记行政风控预警</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">风险预警名称 *</label>
              <Input
                placeholder="例如：消防值班巡检逾期未签到"
                value={riskForm.riskName}
                onChange={(e) => setRiskForm({ ...riskForm, riskName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">业务类型</label>
              <Select
                value={riskForm.businessType}
                onValueChange={(v) =>
                  setRiskForm({ ...riskForm, businessType: String(v ?? 'ADMIN') })
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {RISK_BUSINESS_TYPE_OPTIONS.find((b) => b.value === riskForm.businessType)
                      ?.label ?? '综合行政'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {RISK_BUSINESS_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">风险等级</label>
              <Select
                value={riskForm.riskLevel}
                onValueChange={(v) =>
                  setRiskForm({ ...riskForm, riskLevel: String(v ?? 'MEDIUM') })
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {RISK_LEVEL_META[riskForm.riskLevel]?.label ?? '中危'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="HIGH">高危</SelectItem>
                  <SelectItem value="MEDIUM">中危</SelectItem>
                  <SelectItem value="LOW">低危</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">关联业务 ID（选填）</label>
              <Input
                type="number"
                placeholder="关联单据ID"
                value={riskForm.businessId}
                onChange={(e) => setRiskForm({ ...riskForm, businessId: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">风险编码（选填）</label>
              <Input
                placeholder="留空自动生成"
                value={riskForm.riskCode}
                onChange={(e) => setRiskForm({ ...riskForm, riskCode: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">初始责任人姓名（选填）</label>
              <Input
                placeholder="输入跟进责任人"
                value={riskForm.ownerName}
                onChange={(e) => setRiskForm({ ...riskForm, ownerName: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">风险详情与处置建议</label>
              <Textarea
                rows={3}
                placeholder="描述异常情况与整改建议..."
                value={riskForm.handleRemark}
                onChange={(e) => setRiskForm({ ...riskForm, handleRemark: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRiskCreateOpen(false)}>
              取消
            </Button>
            <Button
              disabled={createRiskMutation.isPending}
              onClick={() => createRiskMutation.mutate()}
            >
              提交登记
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 指派风险责任人弹窗 ==================== */}
      <Dialog
        open={Boolean(assignRiskTarget)}
        onOpenChange={(open) => {
          if (!open) setAssignRiskTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>指派风控责任人</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="text-muted-foreground">
              预警项：<strong className="text-foreground">{assignRiskTarget?.riskName}</strong>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="font-medium text-foreground">责任人用户 ID *</label>
                <Input
                  type="number"
                  placeholder="用户ID"
                  value={assignForm.ownerId}
                  onChange={(e) => setAssignForm({ ...assignForm, ownerId: e.target.value })}
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">责任人姓名</label>
                <Input
                  placeholder="输入姓名"
                  value={assignForm.ownerName}
                  onChange={(e) => setAssignForm({ ...assignForm, ownerName: e.target.value })}
                />
              </div>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">指派说明</label>
              <Textarea
                rows={2}
                placeholder="填写排查与整改要求..."
                value={assignForm.remark}
                onChange={(e) => setAssignForm({ ...assignForm, remark: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setAssignRiskTarget(null)}>
              取消
            </Button>
            <Button
              disabled={assignRiskMutation.isPending}
              onClick={() => assignRiskMutation.mutate()}
            >
              确认指派
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 更新风险处置状态弹窗 ==================== */}
      <Dialog
        open={Boolean(statusRiskTarget)}
        onOpenChange={(open) => {
          if (!open) setStatusRiskTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>更新风险处置状态</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="text-muted-foreground">
              预警项：<strong className="text-foreground">{statusRiskTarget?.riskName}</strong>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">目标状态</label>
              <Select
                value={statusForm.riskStatus}
                onValueChange={(v) =>
                  setStatusForm({ ...statusForm, riskStatus: String(v ?? 'HANDLING') })
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {RISK_STATUS_META[statusForm.riskStatus]?.label ?? statusForm.riskStatus}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="OPEN">待处理</SelectItem>
                  <SelectItem value="HANDLING">处理中</SelectItem>
                  <SelectItem value="CLOSED">已关闭</SelectItem>
                  <SelectItem value="IGNORED">已忽略</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">处置说明</label>
              <Textarea
                rows={3}
                placeholder="记录核查结论、整改措施或关闭依据..."
                value={statusForm.handleRemark}
                onChange={(e) => setStatusForm({ ...statusForm, handleRemark: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setStatusRiskTarget(null)}>
              取消
            </Button>
            <Button
              disabled={updateRiskStatusMutation.isPending}
              onClick={() => updateRiskStatusMutation.mutate()}
            >
              确认更新
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
