import React, { useMemo, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { hrPerformanceApi } from '@/services/hr/performance';
import type {
  HrAppraisalCycleVO,
  HrTalentPoolVO,
  HrTalentReviewVO,
  HrTalentSuccessionPlanVO,
  HrTrainingCourseVO,
  HrTrainingPlanVO,
  HrTrainingRecoveryVO,
  HrTrainingSessionVO,
} from '@/services/hr/types';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

export default function HrPerformanceTalentPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('appraisal');
  const [selectedReviewId, setSelectedReviewId] = useState<number | null>(null);

  const cyclesQuery = useQuery({
    queryKey: ['hr', 'perf', 'cycles'],
    queryFn: () => hrPerformanceApi.listCycles({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'appraisal',
  });

  const plansQuery = useQuery({
    queryKey: ['hr', 'training', 'plans'],
    queryFn: () => hrPerformanceApi.listTrainingPlans({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'training',
  });

  const coursesQuery = useQuery({
    queryKey: ['hr', 'training', 'courses'],
    queryFn: () => hrPerformanceApi.listTrainingCourses({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'training',
  });

  const sessionsQuery = useQuery({
    queryKey: ['hr', 'training', 'sessions'],
    queryFn: () => hrPerformanceApi.listTrainingSessions({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'sessions',
  });

  const recoveriesQuery = useQuery({
    queryKey: ['hr', 'training', 'recoveries'],
    queryFn: () => hrPerformanceApi.listTrainingRecoveries({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'recoveries',
  });

  const reviewsQuery = useQuery({
    queryKey: ['hr', 'talent', 'reviews'],
    queryFn: () => hrPerformanceApi.listTalentReviews({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'talent',
  });

  const nineGridQuery = useQuery({
    queryKey: ['hr', 'talent', 'grid', selectedReviewId],
    queryFn: () => hrPerformanceApi.getNineGrid(selectedReviewId!),
    enabled: selectedReviewId != null,
  });

  const successionQuery = useQuery({
    queryKey: ['hr', 'talent', 'succession'],
    queryFn: () => hrPerformanceApi.listSuccessionPlans({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'succession',
  });

  const poolsQuery = useQuery({
    queryKey: ['hr', 'talent', 'pools'],
    queryFn: () => hrPerformanceApi.listTalentPools({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'succession',
  });

  const cycleColumns = useMemo<DataTableColumn<HrAppraisalCycleVO>[]>(
    () => [
      { key: 'code', title: '周期编码', width: 130, render: (r) => r.cycleCode || `#${r.cycleId}` },
      { key: 'name', title: '绩效周期名称', render: (r) => <span className="font-medium">{r.cycleName}</span> },
      { key: 'type', title: '类型', width: 100, render: (r) => r.cycleType || '—' },
      { key: 'period', title: '考核时段', render: (r) => `${formatDateText(r.startDate)} ~ ${formatDateText(r.endDate)}` },
      { key: 'cnt', title: '参评人数', width: 95, align: 'right', render: (r) => r.participantCount ?? 0 },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="绩效、培训与人才盘点"
        actions={
          <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr'] })}>
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="appraisal">绩效周期与校准</TabsTrigger>
          <TabsTrigger value="training">培训计划与课程库</TabsTrigger>
          <TabsTrigger value="sessions">开班与考试发证</TabsTrigger>
          <TabsTrigger value="recoveries">培训协议违约追偿</TabsTrigger>
          <TabsTrigger value="talent">人才盘点与九宫格</TabsTrigger>
          <TabsTrigger value="succession">继任者计划与人才池</TabsTrigger>
        </TabsList>

        <TabsContent value="appraisal" className="p-4">
          <DataTablePro columns={cycleColumns} data={cyclesQuery.data?.items ?? []} rowKey={(r) => r.cycleId} loading={cyclesQuery.isLoading} />
        </TabsContent>

        <TabsContent value="training" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">年度培训计划</h3>
            <DataTablePro<HrTrainingPlanVO>
              columns={[
                { key: 'name', title: '计划名称', render: (r) => <span className="font-medium">{r.planName}</span> },
                { key: 'year', title: '年度', width: 80, render: (r) => r.year ?? '—' },
                { key: 'budget', title: '预算', width: 110, align: 'right', render: (r) => formatMoney(r.budgetAmount) },
                { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={plansQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={plansQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">课程目录</h3>
            <DataTablePro<HrTrainingCourseVO>
              columns={[
                { key: 'name', title: '课程名称', render: (r) => <span className="font-medium">{r.courseName}</span> },
                { key: 'mode', title: '授课方式', width: 95, render: (r) => r.deliveryMode || '—' },
                { key: 'hrs', title: '学时', width: 75, align: 'right', render: (r) => r.durationHours ?? 0 },
                { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={coursesQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={coursesQuery.isLoading}
            />
          </div>
        </TabsContent>

        <TabsContent value="sessions" className="p-4">
          <DataTablePro<HrTrainingSessionVO>
            columns={[
              { key: 'code', title: '班期编码', width: 130, render: (r) => r.sessionCode || `#${r.id}` },
              { key: 'name', title: '培训班期', render: (r) => <span className="font-medium">{r.sessionName}</span> },
              { key: 'course', title: '关联课程', render: (r) => r.courseName || '—' },
              { key: 'cap', title: '报名/容量', width: 100, align: 'right', render: (r) => `${r.enrolledCount ?? 0} / ${r.capacity ?? 0}` },
              { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            ]}
            data={sessionsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={sessionsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="recoveries" className="p-4">
          <DataTablePro<HrTrainingRecoveryVO>
            columns={[
              { key: 'no', title: '协议编号', width: 140, render: (r) => r.recoveryNo || `#${r.recoveryId}` },
              { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{r.employeeName || '—'}</span> },
              { key: 'course', title: '培训项目', render: (r) => r.courseName || '—' },
              { key: 'cost', title: '培训费用', width: 120, align: 'right', render: (r) => formatMoney(r.trainingCost) },
              { key: 'rec', title: '应追偿金额', width: 120, align: 'right', render: (r) => formatMoney(r.recoverableAmount) },
              { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            ]}
            data={recoveriesQuery.data?.items ?? []}
            rowKey={(r) => r.recoveryId}
            loading={recoveriesQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="talent" className="p-4">
          <DataTablePro<HrTalentReviewVO>
            columns={[
              { key: 'code', title: '盘点编号', width: 135, render: (r) => r.reviewCode || `#${r.id}` },
              { key: 'name', title: '人才盘点项目', render: (r) => <span className="font-medium">{r.reviewName}</span> },
              { key: 'year', title: '年度', width: 85, render: (r) => r.reviewYear ?? '—' },
              { key: 'cnt', title: '盘点人数', width: 95, align: 'right', render: (r) => r.participantCount ?? 0 },
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
            ]}
            data={reviewsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={reviewsQuery.isLoading}
            onRowClick={(r) => setSelectedReviewId(r.id)}
          />
        </TabsContent>

        <TabsContent value="succession" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">关键岗位继任计划</h3>
            <DataTablePro<HrTalentSuccessionPlanVO>
              columns={[
                { key: 'pos', title: '关键职位', render: (r) => <span className="font-medium">{r.positionName || r.planName || `#${r.id}`}</span> },
                { key: 'inc', title: '现任者', render: (r) => r.incumbentName || '—' },
                { key: 'cnt', title: '继任人数', width: 90, align: 'right', render: (r) => r.successorCount ?? 0 },
                { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={successionQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={successionQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">高潜人才池</h3>
            <DataTablePro<HrTalentPoolVO>
              columns={[
                { key: 'name', title: '人才池名称', render: (r) => <span className="font-medium">{r.poolName}</span> },
                { key: 'type', title: '类型', render: (r) => r.poolType || '—' },
                { key: 'cnt', title: '在池人数', width: 90, align: 'right', render: (r) => r.memberCount ?? 0 },
              ]}
              data={poolsQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={poolsQuery.isLoading}
            />
          </div>
        </TabsContent>
      </Tabs>

      <DetailDrawer
        open={selectedReviewId != null}
        onOpenChange={(open) => { if (!open) setSelectedReviewId(null); }}
        size="xl"
        title="人才九宫格盘点视图"
        description="按绩效 × 潜力九宫格自动分布"
      >
        {nineGridQuery.isLoading ? (
          <div className="py-10 text-center text-xs text-muted-foreground">正在加载九宫格数据...</div>
        ) : (
          <div className="grid grid-cols-1 gap-3 md:grid-cols-3">
            {(nineGridQuery.data?.cells ?? []).map((cell) => (
              <Card key={cell.cellCode} className="p-3">
                <div className="mb-2 flex items-center justify-between">
                  <span className="text-xs font-semibold text-foreground">{cell.label || cell.cellCode}</span>
                  <Badge tone="info">{cell.employees?.length ?? 0} 人</Badge>
                </div>
                <div className="space-y-1">
                  {(cell.employees ?? []).map((emp) => (
                    <div key={emp.employeeId} className="rounded-[6px] bg-muted/50 px-2 py-1 text-xs">
                      <span className="font-medium text-foreground">{emp.employeeName}</span>
                      {emp.deptName ? <span className="ml-1.5 text-muted-foreground">{emp.deptName}</span> : null}
                    </div>
                  ))}
                  {(cell.employees ?? []).length === 0 ? (
                    <div className="py-2 text-center text-[11px] text-muted-foreground">暂无人员</div>
                  ) : null}
                </div>
              </Card>
            ))}
          </div>
        )}
      </DetailDrawer>
    </div>
  );
}
