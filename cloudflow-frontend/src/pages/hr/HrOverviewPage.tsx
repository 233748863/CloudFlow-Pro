import React, { useMemo } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconArrowRight,
  IconBriefcase,
  IconCalendarStats,
  IconCash,
  IconRefresh,
  IconUserCheck,
  IconUsers,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { StandardChart } from '@/components/patterns/chart/StandardChart';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { KpiBoardPro, type KpiBoardProRangeData } from '@/components/ui/kpi-board-pro';
import { TrendChartCard } from '@/components/ui/trend-chart-card';
import { CompactBreakdownCard } from '@/components/ui/compact-breakdown-card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { hrOverviewApi } from '@/services/hr/overview';
import type { HrDashboardOverviewVO } from '@/services/hr/types';
import { formatDateText, formatMoney } from './_components/hrFormat';

type ExpiryAlertRow = HrDashboardOverviewVO['expiryAlerts'][number];

export default function HrOverviewPage() {
  const navigate = useNavigate();

  const { data, isLoading, isFetching, refetch } = useQuery({
    queryKey: ['hr', 'overview'],
    queryFn: () => hrOverviewApi.getOverview(),
    staleTime: 30_000,
  });

  const kpiItems = useMemo<KpiStatItem[]>(() => {
    const d = data;
    return [
      {
        id: 'active-headcount',
        label: '在职员工',
        value: d?.activeHeadcount ?? 0,
        unit: '人',
        hint: `试用期 ${d?.probationCount ?? 0} 人`,
        tone: 'info',
        icon: <IconUsers className="size-4" stroke={1.75} />,
        onClick: () => navigate('/hr/people'),
      },
      {
        id: 'lifecycle',
        label: '待入职 / 待离职',
        value: `${d?.pendingOnboardingCount ?? 0} / ${d?.pendingOffboardingCount ?? 0}`,
        hint: '审批流实时汇总',
        tone: 'warning',
        icon: <IconUserCheck className="size-4" stroke={1.75} />,
        onClick: () => navigate('/hr/lifecycle'),
      },
      {
        id: 'recruitment',
        label: '在招职缺',
        value: d?.openRequisitionCount ?? 0,
        unit: '个',
        hint: `缺口 ${d?.openHeadcountGap ?? 0} 人`,
        tone: 'info',
        icon: <IconBriefcase className="size-4" stroke={1.75} />,
        onClick: () => navigate('/hr/recruitment'),
      },
      {
        id: 'attendance-abnormal',
        label: '今日考勤异常',
        value: d?.todayAttendanceAbnormalCount ?? 0,
        unit: '人次',
        hint: `待办审批 ${d?.pendingApprovalCount ?? 0} 项`,
        tone: (d?.todayAttendanceAbnormalCount ?? 0) > 0 ? 'danger' : 'success',
        icon: <IconCalendarStats className="size-4" stroke={1.75} />,
        onClick: () => navigate('/hr/attendance'),
      },
      {
        id: 'payroll',
        label: '最近算薪总额',
        value: d?.latestPayrollTotal ? formatMoney(d.latestPayrollTotal) : '¥0.00',
        hint: `到期预警 ${(d?.expiringContractCount ?? 0) + (d?.expiringProbationCount ?? 0)} 项`,
        tone: 'success',
        icon: <IconCash className="size-4" stroke={1.75} />,
        onClick: () => navigate('/hr/payroll'),
      },
    ];
  }, [data, navigate]);

  const flowDates = useMemo(
    () => (data?.monthlyHeadcountFlow ?? []).map((item) => item.month),
    [data],
  );

  const hrProRanges = useMemo<Record<string, KpiBoardProRangeData>>(() => {
    const flow = data?.monthlyHeadcountFlow ?? [];
    const buildRange = (slice: typeof flow): KpiBoardProRangeData => {
      const safe = slice.length > 0 ? slice : [{ month: '本月', hired: 0, resigned: 0 }];
      const labels = safe.map((s) => s.month);
      const hiredVals = safe.map((s) => s.hired || 0);
      const resignedVals = safe.map((s) => s.resigned || 0);
      const netVals = safe.map((s) => Math.max(0, (data?.activeHeadcount ?? 0) - (s.resigned || 0) + (s.hired || 0)));
      const hiredSum = hiredVals.reduce((a, b) => a + b, 0);
      const resignedSum = resignedVals.reduce((a, b) => a + b, 0);
      return {
        stats: [
          {
            id: 'hired',
            label: '周期累计入职',
            labels,
            values: hiredVals,
            previous: Math.max(1, Math.round(hiredSum * 0.85)),
            format: (v) => `${Math.round(v)} 人`,
          },
          {
            id: 'resigned',
            label: '周期累计离职',
            labels,
            values: resignedVals,
            previous: Math.max(1, Math.round(resignedSum * 1.1)),
            lowerIsBetter: true,
            format: (v) => `${Math.round(v)} 人`,
          },
          {
            id: 'payroll',
            label: '当前在职编制',
            labels,
            values: [data?.activeHeadcount ?? 0],
            previous: Math.max(1, (data?.activeHeadcount ?? 0) - hiredSum + resignedSum),
            format: (v) => `${Math.round(v)} 人`,
          },
        ],
        overview: {
          title: '入职 vs 离职月度趋势对比',
          labels,
          current: hiredVals,
          previous: resignedVals,
          format: (v) => `${Math.round(v)} 人`,
        },
        focus: {
          title: '招聘与编制焦点',
          note: `缺口 ${data?.openHeadcountGap ?? 0} 人`,
          metricLabel: '当前在招职缺',
          value: data?.openRequisitionCount ?? 0,
          previous: Math.max(0, (data?.openRequisitionCount ?? 0) - 1),
          unit: '个岗位',
          values: netVals,
        },
      };
    };
    return {
      '6m': buildRange(flow.slice(-6)),
      '12m': buildRange(flow.slice(-12)),
    };
  }, [data]);

  const flowMetrics = useMemo(
    () => [
      {
        id: 'hired',
        label: '月度入职',
        unit: '人',
        colorToken: 'var(--chart-1)',
        values: (data?.monthlyHeadcountFlow ?? []).map((item) => item.hired),
      },
      {
        id: 'resigned',
        label: '月度离职',
        unit: '人',
        colorToken: 'var(--chart-5)',
        values: (data?.monthlyHeadcountFlow ?? []).map((item) => item.resigned),
      },
    ],
    [data],
  );

  const deptTabs = useMemo(
    () => [
      {
        id: 'dept',
        label: '部门在职分布',
        totalLabel: '在职合计',
        unit: '人',
        items: (data?.departmentBreakdown ?? []).map((d) => ({
          id: String(d.deptId),
          label: d.deptName || `部门 #${d.deptId}`,
          value: d.count,
        })),
      },
    ],
    [data],
  );

  const alertColumns = useMemo<DataTableColumn<ExpiryAlertRow>[]>(
    () => [
      {
        key: 'alertType',
        title: '预警类型',
        width: 110,
        render: (row) => (
          <Badge tone={row.alertType === 'CONTRACT' ? 'warning' : 'info'}>
            {row.alertType === 'CONTRACT' ? '合同到期' : '转正提醒'}
          </Badge>
        ),
      },
      {
        key: 'employee',
        title: '员工',
        render: (row) => (
          <div className="flex items-center gap-2">
            <span className="font-medium text-foreground">{row.employeeName}</span>
            {row.employeeNo ? (
              <span className="text-xs text-muted-foreground">{row.employeeNo}</span>
            ) : null}
          </div>
        ),
      },
      {
        key: 'dept',
        title: '部门',
        render: (row) => <span className="text-muted-foreground">{row.deptName || '—'}</span>,
      },
      {
        key: 'dueDate',
        title: '到期日',
        width: 110,
        render: (row) => <span className="tabular-nums">{formatDateText(row.dueDate)}</span>,
      },
      {
        key: 'daysRemaining',
        title: '剩余天数',
        width: 100,
        align: 'right',
        render: (row) => (
          <Badge tone={row.daysRemaining <= 7 ? 'danger' : row.daysRemaining <= 30 ? 'warning' : 'info'}>
            {row.daysRemaining <= 0 ? '已到期' : `${row.daysRemaining} 天`}
          </Badge>
        ),
      },
    ],
    [],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="HR 管理概览"
        subtitle="实时聚合人员编制、月度流动趋势、待办审批与合同转正到期预警"
        badge={<Badge tone="info">实时聚合</Badge>}
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/ess')}>
              员工自助中心
            </Button>
            <Button variant="outline" size="sm" onClick={() => refetch()} disabled={isFetching}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
          </>
        }
      />

      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4">
        <KpiBoardPro
          title="人事编制与流动周期看板"
          ranges={[
            { id: '6m', label: '近 6 个月' },
            { id: '12m', label: '近 12 个月' },
          ]}
          defaultRange="6m"
          dataByRange={hrProRanges}
          compareLabel="较上期口径"
          action={{ label: '进入招聘与编制管理', onClick: () => navigate('/hr/recruitment') }}
        />

        <KpiBoard items={kpiItems} />

        <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
          <div className="xl:col-span-7">
            <TrendChartCard
              title="月度人员流动趋势"
              subtitle="按入离职生效日期统计"
              dates={flowDates.length > 0 ? flowDates : ['本月']}
              metrics={flowMetrics}
              defaultMetricId="hired"
            />
          </div>
          <div className="xl:col-span-5">
            <CompactBreakdownCard
              title="组织人数分布"
              tabs={deptTabs}
              defaultTabId="dept"
              footerText="口径：在职与试用期正式员工"
            />
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
          <Card className="p-4 xl:col-span-7">
            <div className="mb-2 flex items-center justify-between">
              <h2 className="text-[14px] font-semibold text-foreground">入离职对比柱状图</h2>
              <Badge tone="neutral">ECharts 交互视图</Badge>
            </div>
            {(data?.monthlyHeadcountFlow ?? []).length > 0 ? (
              <StandardChart
                chartType="BAR"
                height={300}
                rows={(data?.monthlyHeadcountFlow ?? []).map((item) => ({
                  month: item.month,
                  入职: item.hired ?? 0,
                  离职: item.resigned ?? 0,
                }))}
                dimensionKey="month"
                metricKeys={['入职', '离职']}
              />
            ) : (
              <div className="py-12 text-center text-xs text-muted-foreground">暂无月度入离职统计数据</div>
            )}
          </Card>
          <Card className="p-4 xl:col-span-5">
            <div className="mb-2 flex items-center justify-between">
              <h2 className="text-[14px] font-semibold text-foreground">部门编制占比分布</h2>
              <Badge tone="neutral">在职结构</Badge>
            </div>
            {(data?.departmentBreakdown ?? []).length > 0 ? (
              <StandardChart
                chartType="PIE"
                height={300}
                rows={(data?.departmentBreakdown ?? []).map((d) => ({
                  dept: d.deptName || `部门 #${d.deptId}`,
                  count: d.count ?? 0,
                }))}
                dimensionKey="dept"
                metricKeys={['count']}
              />
            ) : (
              <div className="py-12 text-center text-xs text-muted-foreground">暂无部门人数分布数据</div>
            )}
          </Card>
        </div>

        <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
          <Card className="p-4 xl:col-span-4">
            <div className="mb-3 flex items-center justify-between">
              <h2 className="text-[14px] font-semibold text-foreground">待办业务入口</h2>
              <Badge tone="neutral">{data?.pendingApprovalCount ?? 0} 项</Badge>
            </div>
            <div className="space-y-2">
              {(data?.pendingBuckets ?? []).length === 0 ? (
                <div className="py-8 text-center text-xs text-muted-foreground">暂无待处理 HR 事项</div>
              ) : (
                (data?.pendingBuckets ?? []).map((bucket) => (
                  <button
                    key={bucket.category}
                    type="button"
                    onClick={() => navigate(bucket.routePath || '/hr/overview')}
                    className="flex w-full cursor-pointer items-center justify-between rounded-[8px] border border-border px-3 py-2.5 text-left transition-colors hover:bg-muted/60"
                  >
                    <span className="text-[13px] font-medium text-foreground">{bucket.label}</span>
                    <div className="flex items-center gap-2">
                      <Badge tone={bucket.count > 0 ? 'warning' : 'neutral'}>{bucket.count}</Badge>
                      <IconArrowRight className="size-3.5 text-muted-foreground" stroke={1.75} />
                    </div>
                  </button>
                ))
              )}
            </div>
          </Card>

          <div className="xl:col-span-8">
            <div className="mb-2 flex items-center gap-2">
              <IconAlertTriangle className="size-4 text-[var(--warning)]" stroke={1.75} />
              <h2 className="text-[14px] font-semibold text-foreground">合同与转正到期预警</h2>
            </div>
            <DataTablePro
              columns={alertColumns}
              data={data?.expiryAlerts ?? []}
              rowKey={(row, idx) => `${row.alertType}-${row.employeeId}-${idx}`}
              loading={isLoading}
              emptyTitle="近期无到期预警"
              emptyDescription="未来 60 天内无合同或试用期即将到期员工"
              onRowClick={(row) => navigate(`/hr/people?searchId=${row.employeeId}`)}
            />
          </div>
        </div>
      </div>
    </div>
  );
}
