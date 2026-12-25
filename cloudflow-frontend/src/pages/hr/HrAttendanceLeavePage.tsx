import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconLock, IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
import { hrAttendanceApi } from '@/services/hr/attendance';
import type {
  HrAttendanceAppealVO,
  HrAttendanceMonthlyVO,
  HrAttendanceRecordVO,
  HrLeaveQuotaVO,
  HrOvertimeVO,
  HrShiftRequestVO,
  HrShiftVO,
  HrTimeRequestVO,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatDateTimeText, statusMeta } from './_components/hrFormat';

export default function HrAttendanceLeavePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('records');
  const [yearMonth, setYearMonth] = useState(() => new Date().toISOString().slice(0, 7));
  const [pageNum, setPageNum] = useState(1);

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
    enabled: activeTab === 'shifts',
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

  const confirmMonthlyMutation = useMutation({
    mutationFn: ({ employeeId, month }: { employeeId: number; month: string }) =>
      hrAttendanceApi.confirmMonthly(employeeId, month),
    onSuccess: () => {
      toast.success('月度考勤已锁账确认');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'attendance', 'monthly'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '月度考勤锁账失败')),
  });

  const recordColumns = useMemo<DataTableColumn<HrAttendanceRecordVO>[]>(
    () => [
      { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{r.employeeName || `#${r.employeeId}`}</span> },
      { key: 'date', title: '考勤日期', width: 110, render: (r) => formatDateText(r.attendanceDate) },
      { key: 'in', title: '上班打卡', width: 140, render: (r) => formatDateTimeText(r.checkInTime) },
      { key: 'out', title: '下班打卡', width: 140, render: (r) => formatDateTimeText(r.checkOutTime) },
      { key: 'late', title: '迟到/早退(分)', width: 110, align: 'right', render: (r) => `${r.lateMinutes ?? 0} / ${r.earlyExitMinutes ?? 0}` },
      { key: 'status', title: '状态', width: 96, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
    ],
    [],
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
          <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr', 'attendance'] })}>
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="records">每日考勤记录</TabsTrigger>
          <TabsTrigger value="monthly">月度汇总与锁账</TabsTrigger>
          <TabsTrigger value="shifts">班次与排班</TabsTrigger>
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
          <div className="flex items-center gap-2">
            <Input type="month" value={yearMonth} onChange={(e) => setYearMonth(e.target.value)} className="w-44" />
          </div>
          <DataTablePro columns={monthlyColumns} data={monthlyQuery.data ?? []} rowKey={(r) => r.id} loading={monthlyQuery.isLoading} />
        </TabsContent>

        <TabsContent value="shifts" className="p-4">
          <DataTablePro<HrShiftVO>
            columns={[
              { key: 'code', title: '班次编码', width: 120, render: (r) => r.shiftCode },
              { key: 'name', title: '班次名称', render: (r) => <span className="font-medium">{r.shiftName}</span> },
              { key: 'time', title: '起止时间', render: (r) => `${r.startTime} ~ ${r.endTime}` },
              { key: 'grace', title: '宽限(分)', width: 100, render: (r) => `${r.lateGraceMinutes ?? 0} / ${r.earlyExitGraceMinutes ?? 0}` },
            ]}
            data={shiftsQuery.data ?? []}
            rowKey={(r) => r.id}
            loading={shiftsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="leave" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">请假/补卡/出差单</h3>
            <DataTablePro<HrTimeRequestVO>
              columns={[
                { key: 'emp', title: '员工', render: (r) => r.employeeName || `#${r.employeeId}` },
                { key: 'type', title: '类型', render: (r) => r.requestType },
                { key: 'period', title: '时段', render: (r) => `${formatDateText(r.startTime)} ~ ${formatDateText(r.endTime)}` },
                { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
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
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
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
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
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
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            ]}
            data={appealsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={appealsQuery.isLoading}
          />
        </TabsContent>
      </Tabs>
    </div>
  );
}
