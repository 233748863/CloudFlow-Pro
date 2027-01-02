import React, { useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useAuth } from '@/context/AuthContext';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAdjustments,
  IconCalculator,
  IconLock,
  IconPlus,
  IconRefresh,
  IconSend,
  IconTrash,
  IconX,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { ApprovalStatusBadge } from '@/components/patterns/workflow';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrAttendanceApi } from '@/services/hr/attendance';
import type {
  HrAttendanceAppealVO,
  HrAttendanceMonthlyVO,
  HrAttendanceRecordVO,
  HrAttendanceRuleVO,
  HrLeaveQuotaVO,
  HrOvertimeVO,
  HrScheduleAssignmentVO,
  HrShiftRequestVO,
  HrShiftVO,
  HrTimeRequestVO,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatDateTimeText, statusMeta } from './_components/hrFormat';

function toIsoDateTime(value: string): string {
  if (!value) return '';
  return value.length === 16 ? `${value}:00` : value;
}

export default function HrAttendanceLeavePage({ defaultTab = 'records' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuth();
  const canManageAttendance = hasPermission(['hr:attendance:manage', 'hr:attendance:edit', 'hr:attendance:confirm']);
  const allowedTabs = useMemo(
    () =>
      canManageAttendance
        ? (['records', 'monthly', 'shifts', 'leave', 'overtime', 'shift-requests', 'appeals'] as const)
        : (['records', 'leave', 'overtime', 'shift-requests', 'appeals'] as const),
    [canManageAttendance],
  );
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, allowedTabs);
  const [yearMonth, setYearMonth] = useState(() => new Date().toISOString().slice(0, 7));
  const [pageNum, setPageNum] = useState(1);

  // 弹窗状态
  const [recalcOpen, setRecalcOpen] = useState(false);
  const [recalcForm, setRecalcForm] = useState({
    startDate: new Date().toISOString().slice(0, 8) + '01',
    endDate: new Date().toISOString().slice(0, 10),
    employeeIds: [] as number[],
  });

  const [adjustRecord, setAdjustRecord] = useState<HrAttendanceRecordVO | null>(null);
  const [adjustForm, setAdjustForm] = useState({ status: 'NORMAL', lateMinutes: '0', earlyExitMinutes: '0', remark: '' });

  const [summarizeEmpId, setSummarizeEmpId] = useState<number | undefined>(undefined);

  const [shiftDialogOpen, setShiftDialogOpen] = useState(false);
  const [shiftForm, setShiftForm] = useState({ shiftCode: '', shiftName: '', startTime: '09:00', endTime: '18:00', lateGraceMinutes: '5', earlyExitGraceMinutes: '5' });

  const [ruleDialogOpen, setRuleDialogOpen] = useState(false);
  const [ruleForm, setRuleForm] = useState({
    ruleCode: '',
    ruleName: '',
    ruleType: 'FIXED',
    shiftId: '',
    geofenceEnabled: false,
    geofenceLatitude: '',
    geofenceLongitude: '',
    geofenceRadius: '300',
    outsidePolicy: 'ALLOW_WITH_FLAG',
    requirePhotoWhenOutside: false,
    requirePhotoAlways: false,
  });

  const [scheduleDialogOpen, setScheduleDialogOpen] = useState(false);
  const [scheduleForm, setScheduleForm] = useState({
    targetType: 'EMPLOYEE' as 'EMPLOYEE' | 'DEPT',
    targetId: undefined as number | undefined,
    targetName: '',
    shiftId: '',
    ruleId: '',
    effectiveStart: new Date().toISOString().slice(0, 10),
    effectiveEnd: '',
  });

  const [leaveTypeOpen, setLeaveTypeOpen] = useState(false);
  const [leaveTypeForm, setLeaveTypeForm] = useState({ leaveCode: '', leaveName: '', maxDaysPerYear: '10', isPaid: '1' });

  const [timeReqOpen, setTimeReqOpen] = useState(false);
  const [timeReqForm, setTimeReqForm] = useState({
    employeeId: undefined as number | undefined,
    requestType: 'LEAVE',
    leaveTypeId: '',
    startTime: '',
    endTime: '',
    duration: '1',
    reason: '',
  });

  const [overtimeOpen, setOvertimeOpen] = useState(false);
  const [overtimeForm, setOvertimeForm] = useState({
    startTime: '',
    endTime: '',
    settleMode: 'COMPENSATORY',
    reason: '',
  });

  const [shiftReqOpen, setShiftReqOpen] = useState(false);
  const [shiftReqForm, setShiftReqForm] = useState({
    requestMode: 'SINGLE' as 'SINGLE' | 'SWAP',
    attendanceDate: new Date().toISOString().slice(0, 10),
    targetShiftId: '',
    swapEmployeeId: undefined as number | undefined,
    reason: '',
  });

  const [appealOpen, setAppealOpen] = useState(false);
  const [appealForm, setAppealForm] = useState({
    employeeId: undefined as number | undefined,
    attendanceDate: new Date().toISOString().slice(0, 10),
    exceptionType: 'MISSING_CHECKIN',
    reason: '',
  });

  const recordsQuery = useQuery({
    queryKey: ['hr', 'attendance', 'records', pageNum],
    queryFn: () => hrAttendanceApi.pageRecords({ pageNum, pageSize: 20 }),
    enabled: activeTab === 'records',
  });

  const monthlyQuery = useQuery({
    queryKey: ['hr', 'attendance', 'monthly', yearMonth],
    queryFn: () => hrAttendanceApi.listMonthly({ yearMonth }),
    enabled: activeTab === 'monthly',
  });

  const shiftsQuery = useQuery({
    queryKey: ['hr', 'attendance', 'shifts'],
    queryFn: () => hrAttendanceApi.listShifts(),
    enabled: activeTab === 'shifts' || shiftReqOpen || ruleDialogOpen || scheduleDialogOpen,
  });

  const rulesQuery = useQuery({
    queryKey: ['hr', 'attendance', 'rules'],
    queryFn: () => hrAttendanceApi.listRules(),
    enabled: activeTab === 'shifts' || scheduleDialogOpen,
  });

  const schedulesQuery = useQuery({
    queryKey: ['hr', 'attendance', 'schedules'],
    queryFn: () => hrAttendanceApi.listSchedules(),
    enabled: activeTab === 'shifts',
  });

  const leaveTypesQuery = useQuery({
    queryKey: ['hr', 'attendance', 'leave-types'],
    queryFn: () => hrAttendanceApi.listLeaveTypes(),
    enabled: activeTab === 'leave' || timeReqOpen,
  });

  const leaveQuotasQuery = useQuery({
    queryKey: ['hr', 'attendance', 'leave-quotas'],
    queryFn: () => hrAttendanceApi.listLeaveQuotas({ year: new Date().getFullYear() }),
    enabled: activeTab === 'leave',
  });

  const timeRequestsQuery = useQuery({
    queryKey: ['hr', 'attendance', 'time-requests'],
    queryFn: () => hrAttendanceApi.listTimeRequests(),
    enabled: activeTab === 'leave',
  });

  const overtimeQuery = useQuery({
    queryKey: ['hr', 'attendance', 'overtime'],
    queryFn: () => hrAttendanceApi.listOvertime({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'overtime',
  });

  const shiftRequestsQuery = useQuery({
    queryKey: ['hr', 'attendance', 'shift-requests'],
    queryFn: () => hrAttendanceApi.listShiftRequests({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'shift-requests',
  });

  const appealsQuery = useQuery({
    queryKey: ['hr', 'attendance', 'appeals'],
    queryFn: () => hrAttendanceApi.listAppeals({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'appeals',
  });

  const invalidateAttendance = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'attendance'] });

  const recalcMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.recalculate({
        startDate: recalcForm.startDate,
        endDate: recalcForm.endDate,
        employeeIds: recalcForm.employeeIds.length > 0 ? recalcForm.employeeIds : undefined,
      }),
    onSuccess: () => {
      toast.success('考勤重算任务已触发');
      setRecalcOpen(false);
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '触发考勤重算失败')),
  });

  const adjustMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.adjustRecord(adjustRecord!.id, {
        status: adjustForm.status,
        lateMinutes: Number(adjustForm.lateMinutes) || 0,
        earlyExitMinutes: Number(adjustForm.earlyExitMinutes) || 0,
        remark: adjustForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('考勤记录已校准');
      setAdjustRecord(null);
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '考勤校准失败')),
  });

  const summarizeMonthlyMutation = useMutation({
    mutationFn: () => hrAttendanceApi.summarizeMonthly(summarizeEmpId!, yearMonth),
    onSuccess: () => {
      toast.success('月度考勤汇总已重新生成');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '生成月度考勤汇总失败')),
  });

  const confirmMonthlyMutation = useMutation({
    mutationFn: ({ employeeId, month }: { employeeId: number; month: string }) =>
      hrAttendanceApi.confirmMonthly(employeeId, month),
    onSuccess: () => {
      toast.success('月度考勤已锁账确认');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '月度考勤锁账失败')),
  });

  const createShiftMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createShift({
        shiftCode: shiftForm.shiftCode.trim(),
        shiftName: shiftForm.shiftName.trim(),
        startTime: `${shiftForm.startTime}:00`,
        endTime: `${shiftForm.endTime}:00`,
        lateGraceMinutes: Number(shiftForm.lateGraceMinutes) || 0,
        earlyExitGraceMinutes: Number(shiftForm.earlyExitGraceMinutes) || 0,
        status: 1,
      }),
    onSuccess: () => {
      toast.success('班次已创建');
      setShiftDialogOpen(false);
      setShiftForm({ shiftCode: '', shiftName: '', startTime: '09:00', endTime: '18:00', lateGraceMinutes: '5', earlyExitGraceMinutes: '5' });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建班次失败')),
  });

  const deleteShiftMutation = useMutation({
    mutationFn: (id: number) => hrAttendanceApi.deleteShift(id),
    onSuccess: () => {
      toast.success('班次已删除');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除班次失败')),
  });

  const createRuleMutation = useMutation({
    mutationFn: () => {
      const configJson = ruleForm.geofenceEnabled
        ? {
            geofence: {
              latitude: Number(ruleForm.geofenceLatitude),
              longitude: Number(ruleForm.geofenceLongitude),
              radiusMeters: Number(ruleForm.geofenceRadius) || 300,
              outsidePolicy: ruleForm.outsidePolicy,
              requirePhotoWhenOutside: ruleForm.requirePhotoWhenOutside,
              requirePhotoAlways: ruleForm.requirePhotoAlways,
            },
          }
        : undefined;
      return hrAttendanceApi.createRule({
        ruleCode: ruleForm.ruleCode.trim(),
        ruleName: ruleForm.ruleName.trim(),
        ruleType: ruleForm.ruleType,
        shiftId: ruleForm.shiftId ? Number(ruleForm.shiftId) : undefined,
        configJson,
        status: 1,
      });
    },
    onSuccess: () => {
      toast.success('考勤规则已创建');
      setRuleDialogOpen(false);
      setRuleForm({
        ruleCode: '',
        ruleName: '',
        ruleType: 'FIXED',
        shiftId: '',
        geofenceEnabled: false,
        geofenceLatitude: '',
        geofenceLongitude: '',
        geofenceRadius: '300',
        outsidePolicy: 'ALLOW_WITH_FLAG',
        requirePhotoWhenOutside: false,
        requirePhotoAlways: false,
      });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建考勤规则失败')),
  });

  const deleteRuleMutation = useMutation({
    mutationFn: (id: number) => hrAttendanceApi.deleteRule(id),
    onSuccess: () => {
      toast.success('考勤规则已删除');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除规则失败')),
  });

  const createScheduleMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createSchedule({
        targetType: scheduleForm.targetType,
        targetId: scheduleForm.targetId,
        targetName: scheduleForm.targetName || undefined,
        shiftId: scheduleForm.shiftId ? Number(scheduleForm.shiftId) : undefined,
        ruleId: scheduleForm.ruleId ? Number(scheduleForm.ruleId) : undefined,
        effectiveStart: scheduleForm.effectiveStart || undefined,
        effectiveEnd: scheduleForm.effectiveEnd || undefined,
      }),
    onSuccess: () => {
      toast.success('排班分配已创建');
      setScheduleDialogOpen(false);
      setScheduleForm({
        targetType: 'EMPLOYEE',
        targetId: undefined,
        targetName: '',
        shiftId: '',
        ruleId: '',
        effectiveStart: new Date().toISOString().slice(0, 10),
        effectiveEnd: '',
      });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建排班失败')),
  });

  const deleteScheduleMutation = useMutation({
    mutationFn: (id: number) => hrAttendanceApi.deleteSchedule(id),
    onSuccess: () => {
      toast.success('排班已移除');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '移除排班失败')),
  });

  const createLeaveTypeMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createLeaveType({
        leaveCode: leaveTypeForm.leaveCode.trim(),
        leaveName: leaveTypeForm.leaveName.trim(),
        maxDaysPerYear: Number(leaveTypeForm.maxDaysPerYear) || 0,
        isPaid: Number(leaveTypeForm.isPaid),
        needQuota: 1,
        unit: 'DAY',
        status: 1,
      }),
    onSuccess: () => {
      toast.success('假种配置已创建');
      setLeaveTypeOpen(false);
      setLeaveTypeForm({ leaveCode: '', leaveName: '', maxDaysPerYear: '10', isPaid: '1' });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建假种失败')),
  });

  const createTimeReqMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createTimeRequest({
        employeeId: timeReqForm.employeeId,
        requestType: timeReqForm.requestType,
        leaveTypeId: timeReqForm.leaveTypeId ? Number(timeReqForm.leaveTypeId) : undefined,
        startTime: toIsoDateTime(timeReqForm.startTime),
        endTime: toIsoDateTime(timeReqForm.endTime),
        duration: Number(timeReqForm.duration) || 1,
        unit: 'DAY',
        reason: timeReqForm.reason.trim(),
      }),
    onSuccess: () => {
      toast.success('假勤申请草稿已创建');
      setTimeReqOpen(false);
      setTimeReqForm({ employeeId: undefined, requestType: 'LEAVE', leaveTypeId: '', startTime: '', endTime: '', duration: '1', reason: '' });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建假勤申请失败')),
  });

  const timeReqActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'cancel' }) =>
      hrAttendanceApi.changeTimeRequestStatus(id, action),
    onSuccess: (_, vars) => {
      toast.success(vars.action === 'submit' ? '已提交审批' : '已撤回申请');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const createOvertimeMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createOvertime(
        {
          startTime: toIsoDateTime(overtimeForm.startTime),
          endTime: toIsoDateTime(overtimeForm.endTime),
          settleMode: overtimeForm.settleMode,
          reason: overtimeForm.reason.trim(),
        },
        crypto.randomUUID(),
      ),
    onSuccess: () => {
      toast.success('加班申请草稿已创建');
      setOvertimeOpen(false);
      setOvertimeForm({ startTime: '', endTime: '', settleMode: 'COMPENSATORY', reason: '' });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建加班申请失败')),
  });

  const submitOvertimeMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrAttendanceApi.submitOvertime(id, version),
    onSuccess: () => {
      toast.success('加班申请已提交审批');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交加班申请失败')),
  });

  const cancelOvertimeMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) =>
      hrAttendanceApi.cancelOvertime(id, version, '申请人主动撤回'),
    onSuccess: () => {
      toast.success('加班申请已撤回');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '撤回加班申请失败')),
  });

  const createShiftReqMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createShiftRequest(
        {
          requestMode: shiftReqForm.requestMode,
          attendanceDate: shiftReqForm.attendanceDate,
          targetShiftId: shiftReqForm.targetShiftId ? Number(shiftReqForm.targetShiftId) : undefined,
          swapEmployeeId: shiftReqForm.requestMode === 'SWAP' ? shiftReqForm.swapEmployeeId : undefined,
          reason: shiftReqForm.reason.trim(),
        },
        crypto.randomUUID(),
      ),
    onSuccess: () => {
      toast.success('调班申请草稿已创建');
      setShiftReqOpen(false);
      setShiftReqForm({
        requestMode: 'SINGLE',
        attendanceDate: new Date().toISOString().slice(0, 10),
        targetShiftId: '',
        swapEmployeeId: undefined,
        reason: '',
      });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建调班申请失败')),
  });

  const submitShiftReqMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrAttendanceApi.submitShiftRequest(id, version),
    onSuccess: () => {
      toast.success('调班申请已提交');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交调班申请失败')),
  });

  const cancelShiftReqMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) =>
      hrAttendanceApi.cancelShiftRequest(id, version, '申请人主动撤回'),
    onSuccess: () => {
      toast.success('调班申请已撤回');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '撤回调班申请失败')),
  });

  const createAppealMutation = useMutation({
    mutationFn: () =>
      hrAttendanceApi.createAppeal({
        employeeId: appealForm.employeeId,
        attendanceDate: appealForm.attendanceDate,
        exceptionType: appealForm.exceptionType,
        reason: appealForm.reason.trim(),
      }),
    onSuccess: () => {
      toast.success('考勤异常申诉已提交');
      setAppealOpen(false);
      setAppealForm({ employeeId: undefined, attendanceDate: new Date().toISOString().slice(0, 10), exceptionType: 'MISSING_CHECKIN', reason: '' });
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交申诉失败')),
  });

  const cancelAppealMutation = useMutation({
    mutationFn: (id: number) => hrAttendanceApi.cancelAppeal(id),
    onSuccess: () => {
      toast.success('考勤申诉已撤回');
      invalidateAttendance();
    },
    onError: (err) => toast.error(getErrorMessage(err, '撤回申诉失败')),
  });

  const recordColumns = useMemo<DataTableColumn<HrAttendanceRecordVO>[]>(
    () => [
      { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{r.employeeName || `#${r.employeeId}`}</span> },
      { key: 'date', title: '考勤日期', width: 110, render: (r) => formatDateText(r.attendanceDate) },
      { key: 'in', title: '上班打卡', width: 140, render: (r) => formatDateTimeText(r.checkInTime) },
      { key: 'out', title: '下班打卡', width: 140, render: (r) => formatDateTimeText(r.checkOutTime) },
      { key: 'late', title: '迟到/早退(分)', width: 110, align: 'right', render: (r) => `${r.lateMinutes ?? 0} / ${r.earlyExitMinutes ?? 0}` },
      { key: 'status', title: '状态', width: 96, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
      ...(canManageAttendance
        ? [
            {
              key: 'ops',
              title: '操作',
              width: 96,
              align: 'right' as const,
              render: (r: HrAttendanceRecordVO) => (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setAdjustRecord(r);
                    setAdjustForm({
                      status: r.status || 'NORMAL',
                      lateMinutes: String(r.lateMinutes ?? 0),
                      earlyExitMinutes: String(r.earlyExitMinutes ?? 0),
                      remark: r.remark || '',
                    });
                  }}
                >
                  <IconAdjustments className="size-3" stroke={1.75} />
                  校准
                </Button>
              ),
            },
          ]
        : []),
    ],
    [canManageAttendance],
  );

  const monthlyColumns = useMemo<DataTableColumn<HrAttendanceMonthlyVO>[]>(
    () => [
      { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{r.employeeName || `#${r.employeeId}`}</span> },
      { key: 'ym', title: '月份', width: 95, render: (r) => `${r.year}-${String(r.month).padStart(2, '0')}` },
      { key: 'days', title: '实出/应出', width: 100, align: 'right', render: (r) => `${r.actualDays ?? 0} / ${r.workDays ?? 0}` },
      { key: 'late', title: '迟到/缺勤', width: 100, align: 'right', render: (r) => `${r.lateTimes ?? 0}次 / ${r.absentDays ?? 0}天` },
      { key: 'ot', title: '加班(h)', width: 90, align: 'right', render: (r) => r.overtimeHours ?? 0 },
      { key: 'status', title: '状态', width: 96, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
      {
        key: 'ops',
        title: '操作',
        width: 100,
        align: 'right',
        render: (r) =>
          r.status !== 'CONFIRMED' && r.status !== 'LOCKED' ? (
            <Button
              variant="outline"
              size="sm"
              onClick={() =>
                confirmMonthlyMutation.mutate({
                  employeeId: r.employeeId,
                  month: `${r.year}-${String(r.month).padStart(2, '0')}`,
                })
              }
            >
              <IconLock className="size-3" stroke={1.75} />
              锁账
            </Button>
          ) : null,
      },
    ],
    [confirmMonthlyMutation],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="考勤与假期中心"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidateAttendance}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {canManageAttendance && activeTab === 'records' ? (
              <Button size="sm" onClick={() => setRecalcOpen(true)}>
                <IconCalculator className="size-3.5" stroke={1.75} />
                重算考勤
              </Button>
            ) : null}
            {activeTab === 'leave' ? (
              <>
                {canManageAttendance ? (
                  <Button variant="outline" size="sm" onClick={() => setLeaveTypeOpen(true)}>
                    <IconPlus className="size-3.5" stroke={1.75} />
                    新增假种
                  </Button>
                ) : null}
                <Button size="sm" onClick={() => setTimeReqOpen(true)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建请假/补卡
                </Button>
              </>
            ) : null}
            {activeTab === 'overtime' ? (
              <Button size="sm" onClick={() => setOvertimeOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                申请加班
              </Button>
            ) : null}
            {activeTab === 'shift-requests' ? (
              <Button size="sm" onClick={() => setShiftReqOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                发起调班
              </Button>
            ) : null}
            {activeTab === 'appeals' ? (
              <Button size="sm" onClick={() => setAppealOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                发起考勤申诉
              </Button>
            ) : null}
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="records">每日考勤记录</TabsTrigger>
          {canManageAttendance ? <TabsTrigger value="monthly">月度汇总与锁账</TabsTrigger> : null}
          {canManageAttendance ? <TabsTrigger value="shifts">班次与排班</TabsTrigger> : null}
          <TabsTrigger value="leave">假勤与额度</TabsTrigger>
          <TabsTrigger value="overtime">加班管理</TabsTrigger>
          <TabsTrigger value="shift-requests">调班申请</TabsTrigger>
          <TabsTrigger value="appeals">考勤异常申诉</TabsTrigger>
        </TabsList>

        <TabsContent value="records" className="p-4">
          <DataTablePro
            columns={recordColumns}
            data={recordsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={recordsQuery.isLoading}
            pageNum={pageNum}
            pageSize={20}
            total={recordsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
          />
        </TabsContent>

        <TabsContent value="monthly" className="space-y-3 p-4">
          <div className="flex flex-wrap items-center gap-2">
            <Input type="month" value={yearMonth} onChange={(e) => setYearMonth(e.target.value)} className="w-40" />
            <div className="w-56">
              <UnifiedOrgPicker
                mode="employee"
                value={summarizeEmpId}
                onChange={(val) => setSummarizeEmpId(typeof val === 'number' ? val : undefined)}
                placeholder="选择员工生成月度汇总…"
              />
            </div>
            <Button
              size="sm"
              variant="outline"
              disabled={!summarizeEmpId || summarizeMonthlyMutation.isPending}
              onClick={() => summarizeMonthlyMutation.mutate()}
            >
              <IconCalculator className="size-3.5" stroke={1.75} />
              生成员工月度汇总
            </Button>
          </div>
          <DataTablePro columns={monthlyColumns} data={monthlyQuery.data ?? []} rowKey={(r) => r.id} loading={monthlyQuery.isLoading} />
        </TabsContent>

        <TabsContent value="shifts" className="space-y-4 overflow-y-auto p-4">
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">班次目录</h3>
              <Button size="sm" variant="outline" onClick={() => setShiftDialogOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建班次
              </Button>
            </div>
            <DataTablePro<HrShiftVO>
              columns={[
                { key: 'code', title: '班次编码', width: 120, render: (r) => r.shiftCode },
                { key: 'name', title: '班次名称', render: (r) => <span className="font-medium">{r.shiftName}</span> },
                { key: 'time', title: '起止时间', render: (r) => `${r.startTime} ~ ${r.endTime}` },
                { key: 'grace', title: '宽限(分)', width: 100, render: (r) => `${r.lateGraceMinutes ?? 0} / ${r.earlyExitGraceMinutes ?? 0}` },
                {
                  key: 'ops',
                  title: '操作',
                  width: 80,
                  align: 'right',
                  render: (r) => (
                    <Button variant="ghost" size="sm" onClick={() => deleteShiftMutation.mutate(r.id)}>
                      <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                    </Button>
                  ),
                },
              ]}
              data={shiftsQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={shiftsQuery.isLoading}
            />
          </div>

          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-semibold text-muted-foreground">考勤规则</h3>
                <Button size="sm" variant="outline" onClick={() => setRuleDialogOpen(true)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建规则
                </Button>
              </div>
              <DataTablePro<HrAttendanceRuleVO>
                columns={[
                  { key: 'code', title: '规则编码', width: 110, render: (r) => r.ruleCode || `#${r.id}` },
                  { key: 'name', title: '规则名称', render: (r) => <span className="font-medium">{r.ruleName}</span> },
                  { key: 'type', title: '类型', width: 90, render: (r) => r.ruleType || 'FIXED' },
                  {
                    key: 'ops',
                    title: '操作',
                    width: 70,
                    align: 'right',
                    render: (r) => (
                      <Button variant="ghost" size="sm" onClick={() => deleteRuleMutation.mutate(r.id)}>
                        <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                      </Button>
                    ),
                  },
                ]}
                data={rulesQuery.data ?? []}
                rowKey={(r) => r.id}
                loading={rulesQuery.isLoading}
              />
            </div>

            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <h3 className="text-xs font-semibold text-muted-foreground">排班分配</h3>
                <Button size="sm" variant="outline" onClick={() => setScheduleDialogOpen(true)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新增排班
                </Button>
              </div>
              <DataTablePro<HrScheduleAssignmentVO>
                columns={[
                  { key: 'target', title: '对象', render: (r) => r.targetName || `${r.targetType} #${r.targetId}` },
                  { key: 'period', title: '生效期', render: (r) => `${formatDateText(r.effectiveStart)} ~ ${formatDateText(r.effectiveEnd)}` },
                  {
                    key: 'ops',
                    title: '操作',
                    width: 70,
                    align: 'right',
                    render: (r) => (
                      <Button variant="ghost" size="sm" onClick={() => deleteScheduleMutation.mutate(r.id)}>
                        <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                      </Button>
                    ),
                  },
                ]}
                data={schedulesQuery.data ?? []}
                rowKey={(r) => r.id}
                loading={schedulesQuery.isLoading}
              />
            </div>
          </div>
        </TabsContent>

        <TabsContent value="leave" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">请假/补卡/出差单</h3>
            <DataTablePro<HrTimeRequestVO>
              columns={[
                { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
                { key: 'type', title: '类型', width: 80, render: (r) => r.requestType },
                { key: 'period', title: '时段', render: (r) => `${formatDateText(r.startTime)} ~ ${formatDateText(r.endTime)}` },
                {
                  key: 'status',
                  title: '状态',
                  width: 100,
                  render: (r) =>
                    r.processInstanceId ? (
                      <ApprovalStatusBadge
                        instanceId={r.processInstanceId}
                        status={r.status}
                        onActionCompleted={() => void timeRequestsQuery.refetch()}
                      />
                    ) : (
                      <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge>
                    ),
                },
                {
                  key: 'ops',
                  title: '操作',
                  width: 120,
                  align: 'right',
                  render: (r) => (
                    <div className="flex justify-end gap-1">
                      {r.status === 'DRAFT' || r.status === 'REJECTED' ? (
                        <Button variant="outline" size="sm" onClick={() => timeReqActionMutation.mutate({ id: r.id, action: 'submit' })}>
                          <IconSend className="size-3" stroke={1.75} />
                          提审
                        </Button>
                      ) : null}
                      {['DRAFT', 'PENDING', 'SUBMITTED', 'APPROVING'].includes(r.status) ? (
                        <Button variant="ghost" size="sm" onClick={() => timeReqActionMutation.mutate({ id: r.id, action: 'cancel' })}>
                          撤回
                        </Button>
                      ) : null}
                    </div>
                  ),
                },
              ]}
              data={timeRequestsQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={timeRequestsQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">年度假期额度</h3>
            <DataTablePro<HrLeaveQuotaVO>
              columns={[
                { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
                { key: 'type', title: '假种', render: (r) => r.leaveTypeName || `#${r.leaveTypeId}` },
                { key: 'bal', title: '剩余 / 总额(天)', align: 'right', render: (r) => `${r.remainingDays} / ${r.totalDays}` },
              ]}
              data={leaveQuotasQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={leaveQuotasQuery.isLoading}
            />
          </div>
        </TabsContent>

        <TabsContent value="overtime" className="p-4">
          <DataTablePro<HrOvertimeVO>
            columns={[
              { key: 'no', title: '单号', width: 140, render: (r) => r.requestNo || `#${r.requestId}` },
              { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
              { key: 'date', title: '加班日期', width: 110, render: (r) => formatDateText(r.overtimeDate) },
              { key: 'hrs', title: '申请/核定(h)', width: 110, align: 'right', render: (r) => `${r.appliedHours ?? 0} / ${r.approvedHours ?? '—'}` },
              { key: 'mode', title: '结算方式', width: 100, render: (r) => r.settlementMode || '—' },
              {
                key: 'status',
                title: '状态',
                width: 104,
                render: (r) =>
                  r.processInstanceId ? (
                    <ApprovalStatusBadge
                      instanceId={r.processInstanceId}
                      status={r.status}
                      onActionCompleted={() => void overtimeQuery.refetch()}
                    />
                  ) : (
                    <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge>
                  ),
              },
              {
                key: 'ops',
                title: '操作',
                width: 140,
                align: 'right',
                render: (r) => (
                  <div className="flex justify-end gap-1">
                    {r.status === 'DRAFT' || r.status === 'REJECTED' ? (
                      <Button variant="outline" size="sm" onClick={() => submitOvertimeMutation.mutate({ id: r.requestId, version: r.version ?? 0 })}>
                        <IconSend className="size-3" stroke={1.75} />
                        提审
                      </Button>
                    ) : null}
                    {['DRAFT', 'SUBMITTED', 'PENDING', 'APPROVING'].includes(r.status) ? (
                      <Button variant="ghost" size="sm" onClick={() => cancelOvertimeMutation.mutate({ id: r.requestId, version: r.version ?? 0 })}>
                        撤回
                      </Button>
                    ) : null}
                  </div>
                ),
              },
            ]}
            data={overtimeQuery.data?.items ?? []}
            rowKey={(r) => r.requestId}
            loading={overtimeQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="shift-requests" className="p-4">
          <DataTablePro<HrShiftRequestVO>
            columns={[
              { key: 'no', title: '单号', width: 140, render: (r) => r.requestNo || `#${r.requestId}` },
              { key: 'emp', title: '申请人', render: (r) => r.employeeName || `#${r.employeeId ?? '-'}` },
              { key: 'type', title: '调班类型', render: (r) => r.requestType || '—' },
              { key: 'dates', title: '日期', render: (r) => `${formatDateText(r.fromDate)} → ${formatDateText(r.toDate)}` },
              {
                key: 'status',
                title: '状态',
                width: 104,
                render: (r) =>
                  r.processInstanceId ? (
                    <ApprovalStatusBadge
                      instanceId={r.processInstanceId}
                      status={r.status}
                      onActionCompleted={() => void shiftRequestsQuery.refetch()}
                    />
                  ) : (
                    <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge>
                  ),
              },
              {
                key: 'ops',
                title: '操作',
                width: 140,
                align: 'right',
                render: (r) => (
                  <div className="flex justify-end gap-1">
                    {r.status === 'DRAFT' ? (
                      <Button variant="outline" size="sm" onClick={() => submitShiftReqMutation.mutate({ id: r.requestId, version: r.version ?? 0 })}>
                        <IconSend className="size-3" stroke={1.75} />
                        提交
                      </Button>
                    ) : null}
                    {['DRAFT', 'WAITING_ACCEPTANCE', 'PENDING', 'APPROVING'].includes(r.status) ? (
                      <Button variant="ghost" size="sm" onClick={() => cancelShiftReqMutation.mutate({ id: r.requestId, version: r.version ?? 0 })}>
                        撤回
                      </Button>
                    ) : null}
                  </div>
                ),
              },
            ]}
            data={shiftRequestsQuery.data?.items ?? []}
            rowKey={(r) => r.requestId}
            loading={shiftRequestsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="appeals" className="p-4">
          <DataTablePro<HrAttendanceAppealVO>
            columns={[
              { key: 'no', title: '申诉单号', width: 140, render: (r) => r.appealNo || `#${r.id}` },
              { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
              { key: 'date', title: '考勤日期', width: 110, render: (r) => formatDateText(r.attendanceDate) },
              { key: 'type', title: '异常类型', width: 110, render: (r) => r.exceptionType },
              { key: 'reason', title: '申诉理由', render: (r) => r.reason },
              {
                key: 'status',
                title: '状态',
                width: 104,
                render: (r) =>
                  (r as { processInstanceId?: string }).processInstanceId ? (
                    <ApprovalStatusBadge
                      instanceId={(r as { processInstanceId?: string }).processInstanceId}
                      status={r.status}
                      onActionCompleted={() => void appealsQuery.refetch()}
                    />
                  ) : (
                    <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge>
                  ),
              },
              {
                key: 'ops',
                title: '操作',
                width: 90,
                align: 'right',
                render: (r) =>
                  ['PENDING', 'SUBMITTED', 'APPROVING', 'DRAFT'].includes(r.status) ? (
                    <Button variant="ghost" size="sm" onClick={() => cancelAppealMutation.mutate(r.id)}>
                      <IconX className="size-3" stroke={1.75} />
                      撤回
                    </Button>
                  ) : null,
              },
            ]}
            data={appealsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={appealsQuery.isLoading}
          />
        </TabsContent>
      </Tabs>

      {/* 重算考勤 */}
      <Dialog open={recalcOpen} onOpenChange={setRecalcOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>批量重算考勤</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开始日期 *</label>
                <Input type="date" value={recalcForm.startDate} onChange={(e) => setRecalcForm((p) => ({ ...p, startDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">结束日期 *</label>
                <Input type="date" value={recalcForm.endDate} onChange={(e) => setRecalcForm((p) => ({ ...p, endDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">指定员工（留空则全员重算）</label>
              <UnifiedOrgPicker
                mode="employee"
                multiple
                value={recalcForm.employeeIds}
                onChange={(val) => setRecalcForm((p) => ({ ...p, employeeIds: Array.isArray(val) ? val : [] }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setRecalcOpen(false)}>取消</Button>
            <Button size="sm" disabled={!recalcForm.startDate || !recalcForm.endDate || recalcMutation.isPending} onClick={() => recalcMutation.mutate()}>
              执行重算
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 校准单条考勤 */}
      <Dialog open={adjustRecord != null} onOpenChange={(o) => { if (!o) setAdjustRecord(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>人工校准考勤记录</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">考勤状态</label>
              <Select value={adjustForm.status} onValueChange={(v) => setAdjustForm((p) => ({ ...p, status: String(v ?? 'NORMAL') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="NORMAL">正常</SelectItem>
                  <SelectItem value="LATE">迟到</SelectItem>
                  <SelectItem value="EARLY_EXIT">早退</SelectItem>
                  <SelectItem value="ABSENT">旷工</SelectItem>
                  <SelectItem value="LEAVE">请假</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">迟到分钟</label>
                <Input type="number" min={0} value={adjustForm.lateMinutes} onChange={(e) => setAdjustForm((p) => ({ ...p, lateMinutes: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">早退分钟</label>
                <Input type="number" min={0} value={adjustForm.earlyExitMinutes} onChange={(e) => setAdjustForm((p) => ({ ...p, earlyExitMinutes: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">校准说明</label>
              <Textarea value={adjustForm.remark} onChange={(e) => setAdjustForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setAdjustRecord(null)}>取消</Button>
            <Button size="sm" disabled={adjustMutation.isPending} onClick={() => adjustMutation.mutate()}>保存校准</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建班次 */}
      <Dialog open={shiftDialogOpen} onOpenChange={setShiftDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建班次</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">班次编码 *</label>
                <Input value={shiftForm.shiftCode} onChange={(e) => setShiftForm((p) => ({ ...p, shiftCode: e.target.value }))} placeholder="DAY-STD" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">班次名称 *</label>
                <Input value={shiftForm.shiftName} onChange={(e) => setShiftForm((p) => ({ ...p, shiftName: e.target.value }))} placeholder="标准白班" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">上班时间</label>
                <Input type="time" value={shiftForm.startTime} onChange={(e) => setShiftForm((p) => ({ ...p, startTime: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">下班时间</label>
                <Input type="time" value={shiftForm.endTime} onChange={(e) => setShiftForm((p) => ({ ...p, endTime: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">迟到宽限(分)</label>
                <Input type="number" min={0} value={shiftForm.lateGraceMinutes} onChange={(e) => setShiftForm((p) => ({ ...p, lateGraceMinutes: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">早退宽限(分)</label>
                <Input type="number" min={0} value={shiftForm.earlyExitGraceMinutes} onChange={(e) => setShiftForm((p) => ({ ...p, earlyExitGraceMinutes: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setShiftDialogOpen(false)}>取消</Button>
            <Button size="sm" disabled={!shiftForm.shiftCode.trim() || !shiftForm.shiftName.trim() || createShiftMutation.isPending} onClick={() => createShiftMutation.mutate()}>保存班次</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建规则 */}
      <Dialog open={ruleDialogOpen} onOpenChange={setRuleDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建考勤规则</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">规则编码 *</label>
                <Input value={ruleForm.ruleCode} onChange={(e) => setRuleForm((p) => ({ ...p, ruleCode: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">规则名称 *</label>
                <Input value={ruleForm.ruleName} onChange={(e) => setRuleForm((p) => ({ ...p, ruleName: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">规则类型</label>
                <Select value={ruleForm.ruleType} onValueChange={(v) => setRuleForm((p) => ({ ...p, ruleType: String(v ?? 'FIXED') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="FIXED">固定班制</SelectItem>
                    <SelectItem value="FLEXIBLE">弹性工时</SelectItem>
                    <SelectItem value="SHIFT">排班制</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">默认班次</label>
                <Select value={ruleForm.shiftId} onValueChange={(v) => setRuleForm((p) => ({ ...p, shiftId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择班次" /></SelectTrigger>
                  <SelectContent>
                    {(shiftsQuery.data ?? []).map((s) => (
                      <SelectItem key={s.id} value={String(s.id)}>{s.shiftName}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="pt-0.5">
              <label className="flex cursor-pointer items-center gap-2 text-xs text-foreground">
                <input
                  type="checkbox"
                  checked={ruleForm.geofenceEnabled}
                  onChange={(e) => setRuleForm((p) => ({ ...p, geofenceEnabled: e.target.checked }))}
                />
                启用定位地理围栏与风控策略
              </label>
            </div>

            {ruleForm.geofenceEnabled ? (
              <div className="space-y-3 rounded-[10px] border border-border bg-muted/20 p-3">
                <div className="grid grid-cols-3 gap-2">
                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">中心纬度 *</label>
                    <Input
                      type="number"
                      step="0.000001"
                      placeholder="31.230416"
                      value={ruleForm.geofenceLatitude}
                      onChange={(e) => setRuleForm((p) => ({ ...p, geofenceLatitude: e.target.value }))}
                    />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">中心经度 *</label>
                    <Input
                      type="number"
                      step="0.000001"
                      placeholder="121.473701"
                      value={ruleForm.geofenceLongitude}
                      onChange={(e) => setRuleForm((p) => ({ ...p, geofenceLongitude: e.target.value }))}
                    />
                  </div>
                  <div className="space-y-1">
                    <label className="text-[11px] text-muted-foreground">允许半径(米) *</label>
                    <Input
                      type="number"
                      min={10}
                      value={ruleForm.geofenceRadius}
                      onChange={(e) => setRuleForm((p) => ({ ...p, geofenceRadius: e.target.value }))}
                    />
                  </div>
                </div>
                <div className="space-y-1">
                  <label className="text-[11px] text-muted-foreground">围栏外/无定位风控策略</label>
                  <Select value={ruleForm.outsidePolicy} onValueChange={(v) => setRuleForm((p) => ({ ...p, outsidePolicy: String(v ?? 'ALLOW_WITH_FLAG') }))}>
                    <SelectTrigger><SelectValue /></SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALLOW_WITH_FLAG">宽松放行（标记异常供人事复核，默认）</SelectItem>
                      <SelectItem value="REQUIRE_OUTSIDE_REMARK">外勤受控（围栏外须填外勤说明）</SelectItem>
                      <SelectItem value="BLOCK">严格管控（围栏外禁止打卡）</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
                <div className="flex flex-wrap items-center gap-4 text-xs">
                  <label className="flex cursor-pointer items-center gap-1.5 text-foreground">
                    <input
                      type="checkbox"
                      checked={ruleForm.requirePhotoWhenOutside}
                      onChange={(e) => setRuleForm((p) => ({ ...p, requirePhotoWhenOutside: e.target.checked }))}
                    />
                    围栏外必须拍照存证
                  </label>
                  <label className="flex cursor-pointer items-center gap-1.5 text-foreground">
                    <input
                      type="checkbox"
                      checked={ruleForm.requirePhotoAlways}
                      onChange={(e) => setRuleForm((p) => ({ ...p, requirePhotoAlways: e.target.checked }))}
                    />
                    每次打卡必须拍照存证
                  </label>
                </div>
              </div>
            ) : null}
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setRuleDialogOpen(false)}>取消</Button>
            <Button size="sm" disabled={!ruleForm.ruleCode.trim() || !ruleForm.ruleName.trim() || createRuleMutation.isPending} onClick={() => createRuleMutation.mutate()}>保存规则</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增排班 */}
      <Dialog open={scheduleDialogOpen} onOpenChange={setScheduleDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增排班分配</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">分配对象类型</label>
                <Select
                  value={scheduleForm.targetType}
                  onValueChange={(v) => setScheduleForm((p) => ({ ...p, targetType: v === 'DEPT' ? 'DEPT' : 'EMPLOYEE', targetId: undefined, targetName: '' }))}
                >
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="EMPLOYEE">按员工</SelectItem>
                    <SelectItem value="DEPT">按部门</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">排班对象 *</label>
                <UnifiedOrgPicker
                  mode={scheduleForm.targetType === 'DEPT' ? 'dept' : 'employee'}
                  value={scheduleForm.targetId}
                  onChange={(val, items) =>
                    setScheduleForm((p) => ({ ...p, targetId: typeof val === 'number' ? val : undefined, targetName: items[0]?.name ?? '' }))
                  }
                />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">班次</label>
                <Select value={scheduleForm.shiftId} onValueChange={(v) => setScheduleForm((p) => ({ ...p, shiftId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择班次" /></SelectTrigger>
                  <SelectContent>
                    {(shiftsQuery.data ?? []).map((s) => (
                      <SelectItem key={s.id} value={String(s.id)}>{s.shiftName}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">考勤规则</label>
                <Select value={scheduleForm.ruleId} onValueChange={(v) => setScheduleForm((p) => ({ ...p, ruleId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择规则" /></SelectTrigger>
                  <SelectContent>
                    {(rulesQuery.data ?? []).map((r) => (
                      <SelectItem key={r.id} value={String(r.id)}>{r.ruleName}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">生效开始</label>
                <Input type="date" value={scheduleForm.effectiveStart} onChange={(e) => setScheduleForm((p) => ({ ...p, effectiveStart: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">生效结束</label>
                <Input type="date" value={scheduleForm.effectiveEnd} onChange={(e) => setScheduleForm((p) => ({ ...p, effectiveEnd: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setScheduleDialogOpen(false)}>取消</Button>
            <Button size="sm" disabled={!scheduleForm.targetId || createScheduleMutation.isPending} onClick={() => createScheduleMutation.mutate()}>保存排班</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增假种 */}
      <Dialog open={leaveTypeOpen} onOpenChange={setLeaveTypeOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增假期类型</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">假种编码 *</label>
                <Input value={leaveTypeForm.leaveCode} onChange={(e) => setLeaveTypeForm((p) => ({ ...p, leaveCode: e.target.value }))} placeholder="ANNUAL" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">假种名称 *</label>
                <Input value={leaveTypeForm.leaveName} onChange={(e) => setLeaveTypeForm((p) => ({ ...p, leaveName: e.target.value }))} placeholder="年休假" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">年度上限(天)</label>
                <Input type="number" min={0} value={leaveTypeForm.maxDaysPerYear} onChange={(e) => setLeaveTypeForm((p) => ({ ...p, maxDaysPerYear: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">是否带薪</label>
                <Select value={leaveTypeForm.isPaid} onValueChange={(v) => setLeaveTypeForm((p) => ({ ...p, isPaid: String(v ?? '1') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="1">带薪</SelectItem>
                    <SelectItem value="0">无薪</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setLeaveTypeOpen(false)}>取消</Button>
            <Button size="sm" disabled={!leaveTypeForm.leaveCode.trim() || !leaveTypeForm.leaveName.trim() || createLeaveTypeMutation.isPending} onClick={() => createLeaveTypeMutation.mutate()}>保存假种</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建请假/补卡 */}
      <Dialog open={timeReqOpen} onOpenChange={setTimeReqOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建假勤申请</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">申请员工 *</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={timeReqForm.employeeId}
                  onChange={(val) => setTimeReqForm((p) => ({ ...p, employeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">申请类型</label>
                <Select value={timeReqForm.requestType} onValueChange={(v) => setTimeReqForm((p) => ({ ...p, requestType: String(v ?? 'LEAVE') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="LEAVE">请假</SelectItem>
                    <SelectItem value="PATCH">补卡</SelectItem>
                    <SelectItem value="OUT">外出</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            {timeReqForm.requestType === 'LEAVE' ? (
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">假种</label>
                <Select value={timeReqForm.leaveTypeId} onValueChange={(v) => setTimeReqForm((p) => ({ ...p, leaveTypeId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择假种" /></SelectTrigger>
                  <SelectContent>
                    {(leaveTypesQuery.data ?? []).map((t) => (
                      <SelectItem key={t.id} value={String(t.id)}>{t.typeName}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            ) : null}
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开始时间 *</label>
                <Input type="datetime-local" value={timeReqForm.startTime} onChange={(e) => setTimeReqForm((p) => ({ ...p, startTime: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">结束时间 *</label>
                <Input type="datetime-local" value={timeReqForm.endTime} onChange={(e) => setTimeReqForm((p) => ({ ...p, endTime: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">时长（天）</label>
              <Input type="number" step="0.5" min={0.5} value={timeReqForm.duration} onChange={(e) => setTimeReqForm((p) => ({ ...p, duration: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">事由 *</label>
              <Textarea value={timeReqForm.reason} onChange={(e) => setTimeReqForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTimeReqOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={!timeReqForm.employeeId || !timeReqForm.startTime || !timeReqForm.endTime || !timeReqForm.reason.trim() || createTimeReqMutation.isPending}
              onClick={() => createTimeReqMutation.mutate()}
            >
              保存草稿
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 申请加班 */}
      <Dialog open={overtimeOpen} onOpenChange={setOvertimeOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起加班申请</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">加班开始 *</label>
                <Input type="datetime-local" value={overtimeForm.startTime} onChange={(e) => setOvertimeForm((p) => ({ ...p, startTime: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">加班结束 *</label>
                <Input type="datetime-local" value={overtimeForm.endTime} onChange={(e) => setOvertimeForm((p) => ({ ...p, endTime: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">结算方式</label>
              <Select value={overtimeForm.settleMode} onValueChange={(v) => setOvertimeForm((p) => ({ ...p, settleMode: String(v ?? 'COMPENSATORY') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="COMPENSATORY">转调休</SelectItem>
                  <SelectItem value="PAY">核算加班费</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">加班事由 *</label>
              <Textarea value={overtimeForm.reason} onChange={(e) => setOvertimeForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setOvertimeOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={!overtimeForm.startTime || !overtimeForm.endTime || !overtimeForm.reason.trim() || createOvertimeMutation.isPending}
              onClick={() => createOvertimeMutation.mutate()}
            >
              创建草稿
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发起调班 */}
      <Dialog open={shiftReqOpen} onOpenChange={setShiftReqOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起调班 / 换班申请</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">调班模式</label>
                <Select value={shiftReqForm.requestMode} onValueChange={(v) => setShiftReqForm((p) => ({ ...p, requestMode: v === 'SWAP' ? 'SWAP' : 'SINGLE' }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="SINGLE">单人调班</SelectItem>
                    <SelectItem value="SWAP">双人互换班</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">考勤日期 *</label>
                <Input type="date" value={shiftReqForm.attendanceDate} onChange={(e) => setShiftReqForm((p) => ({ ...p, attendanceDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">目标班次</label>
              <Select value={shiftReqForm.targetShiftId} onValueChange={(v) => setShiftReqForm((p) => ({ ...p, targetShiftId: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择目标班次" /></SelectTrigger>
                <SelectContent>
                  {(shiftsQuery.data ?? []).map((s) => (
                    <SelectItem key={s.id} value={String(s.id)}>{s.shiftName} ({s.startTime}~{s.endTime})</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            {shiftReqForm.requestMode === 'SWAP' ? (
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">换班对象 *</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={shiftReqForm.swapEmployeeId}
                  onChange={(val) => setShiftReqForm((p) => ({ ...p, swapEmployeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">调班理由 *</label>
              <Textarea value={shiftReqForm.reason} onChange={(e) => setShiftReqForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setShiftReqOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={!shiftReqForm.attendanceDate || !shiftReqForm.reason.trim() || createShiftReqMutation.isPending}
              onClick={() => createShiftReqMutation.mutate()}
            >
              保存草稿
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发起考勤异常申诉 */}
      <Dialog open={appealOpen} onOpenChange={setAppealOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起考勤异常申诉</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">员工 *</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={appealForm.employeeId}
                  onChange={(val) => setAppealForm((p) => ({ ...p, employeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">异常日期 *</label>
                <Input type="date" value={appealForm.attendanceDate} onChange={(e) => setAppealForm((p) => ({ ...p, attendanceDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">异常类型</label>
              <Select value={appealForm.exceptionType} onValueChange={(v) => setAppealForm((p) => ({ ...p, exceptionType: String(v ?? 'MISSING_CHECKIN') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="MISSING_CHECKIN">漏打上班卡</SelectItem>
                  <SelectItem value="MISSING_CHECKOUT">漏打下班卡</SelectItem>
                  <SelectItem value="LATE">迟到申诉</SelectItem>
                  <SelectItem value="ABSENT">旷工申诉</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">申诉理由 *</label>
              <Textarea value={appealForm.reason} onChange={(e) => setAppealForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setAppealOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={!appealForm.employeeId || !appealForm.reason.trim() || createAppealMutation.isPending}
              onClick={() => createAppealMutation.mutate()}
            >
              提交申诉
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
