import React, { useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowRight,
  IconCalculator,
  IconCheck,
  IconPlus,
  IconRefresh,
  IconSend,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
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
import { getErrorMessage } from '@/utils/errorMessage';
import {
  formatCycleTypeLabel,
  formatDateText,
  formatDateTimeText,
  formatMoney,
  formatTalentPoolTypeLabel,
  formatTrainingModeLabel,
  riskLevelMeta,
  statusMeta,
} from './_components/hrFormat';
import { HrPerformanceGovTab } from './_components/HrPerformanceGovTab';

const ACTIVE_AS_ENABLED = { ACTIVE: { label: '启用中', tone: 'success' as const } };
const ACTIVE_AS_ONGOING = { ACTIVE: { label: '进行中', tone: 'info' as const } };

const NINE_BOX_DEFS: Array<{ cell: number; label: string; desc: string }> = [
  { cell: 7, label: '7 · 潜力待发（高潜 / 低绩）', desc: '高潜力 · 低绩效' },
  { cell: 8, label: '8 · 成长之星（高潜 / 中绩）', desc: '高潜力 · 中绩效' },
  { cell: 9, label: '9 · 明星人才（高潜 / 高绩）', desc: '高潜力 · 高绩效' },
  { cell: 4, label: '4 · 待辅导员工（中潜 / 低绩）', desc: '中潜力 · 低绩效' },
  { cell: 5, label: '5 · 核心中坚（中潜 / 中绩）', desc: '中潜力 · 中绩效' },
  { cell: 6, label: '6 · 绩优骨干（中潜 / 高绩）', desc: '中潜力 · 高绩效' },
  { cell: 1, label: '1 · 观察改进（低潜 / 低绩）', desc: '低潜力 · 低绩效' },
  { cell: 2, label: '2 · 熟练执行（低潜 / 中绩）', desc: '低潜力 · 中绩效' },
  { cell: 3, label: '3 · 专业专家（低潜 / 高绩）', desc: '低潜力 · 高绩效' },
];

const NEXT_CYCLE_STATUS: Record<string, { target: string; label: string }> = {
  DRAFT: { target: 'ONGOING', label: '启动周期' },
  ONGOING: { target: 'SCORING', label: '进入评分' },
  SCORING: { target: 'CALIBRATING', label: '进入校准' },
  CALIBRATING: { target: 'COMPLETED', label: '结束归档' },
};

export default function HrPerformanceTalentPage({ defaultTab = 'appraisal' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['appraisal', 'reviews360', 'training', 'sessions', 'recoveries', 'talent', 'succession']);
  const [selectedReviewId, setSelectedReviewId] = useState<number | null>(null);
  const [kraCycle, setKraCycle] = useState<HrAppraisalCycleVO | null>(null);
  const [kraText, setKraText] = useState('核心业绩指标,0.6,季度KPI达成\n跨部门协作与创新,0.4,团队协同贡献');
  const [calCycle, setCalCycle] = useState<HrAppraisalCycleVO | null>(null);
  const [calForm, setCalForm] = useState({ appraisalResultId: '', resultVersion: '0', finalScore: '90', grade: 'A', reason: '校准委员会评审通过' });

  const [cycleOpen, setCycleOpen] = useState(false);
  const [cycleForm, setCycleForm] = useState({
    cycleName: '',
    cycleType: 'QUARTERLY',
    startDate: new Date().toISOString().slice(0, 10),
    endDate: new Date().toISOString().slice(0, 10),
    scopeDeptIds: [] as number[],
    remark: '',
  });

  const [planOpen, setPlanOpen] = useState(false);
  const [planForm, setPlanForm] = useState({
    planName: '',
    year: String(new Date().getFullYear()),
    budget: '50000',
    deptId: undefined as number | undefined,
    description: '',
  });

  const [courseOpen, setCourseOpen] = useState(false);
  const [courseForm, setCourseForm] = useState({ courseCode: '', courseName: '', mode: 'OFFLINE', durationHours: '4', description: '' });

  const [sessionOpen, setSessionOpen] = useState(false);
  const [sessionForm, setSessionForm] = useState({ courseId: '', location: '', startTime: '', endTime: '', capacity: '30', remark: '' });

  const [reviewOpen, setReviewOpen] = useState(false);
  const [reviewForm, setReviewForm] = useState({ reviewName: '', reviewYear: String(new Date().getFullYear()), cycleType: 'YEARLY', deadline: '' });

  const [successionOpen, setSuccessionOpen] = useState(false);
  const [successionForm, setSuccessionForm] = useState({ planName: '', incumbentEmployeeId: undefined as number | undefined, riskLevel: 'MEDIUM', description: '' });

  const [poolOpen, setPoolOpen] = useState(false);
  const [poolForm, setPoolForm] = useState({ poolCode: '', poolName: '', poolType: 'HIGH_POTENTIAL', description: '' });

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
    queryFn: () => hrPerformanceApi.listTrainingCourses({ pageNum: 1, pageSize: 100 }),
    enabled: activeTab === 'training' || activeTab === 'sessions' || sessionOpen,
  });

  const courseNameMap = useMemo(() => {
    const map = new Map<number, string>();
    for (const c of coursesQuery.data?.items ?? []) {
      map.set(c.id, c.courseName);
    }
    return map;
  }, [coursesQuery.data]);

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

  const invalidateAll = () => void queryClient.invalidateQueries({ queryKey: ['hr'] });

  const createCycleMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createCycle({
        cycleName: cycleForm.cycleName.trim(),
        cycleType: cycleForm.cycleType,
        startDate: cycleForm.startDate,
        endDate: cycleForm.endDate,
        scopeDeptIds: cycleForm.scopeDeptIds,
        scopePositionIds: [],
        scopeJobLevelIds: [],
        evaluationMethod: 'KPI',
        finalScoreMode: 'WEIGHTED',
        scoreConfig: { goalWeight: 0.7, review360Weight: 0.3, scaleMin: 0, scaleMax: 100 },
        remark: cycleForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('绩效周期已创建');
      setCycleOpen(false);
      setCycleForm({ cycleName: '', cycleType: 'QUARTERLY', startDate: new Date().toISOString().slice(0, 10), endDate: new Date().toISOString().slice(0, 10), scopeDeptIds: [], remark: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建绩效周期失败')),
  });

  const transitionCycleMutation = useMutation({
    mutationFn: ({ id, targetStatus, version }: { id: number; targetStatus: string; version: number }) =>
      hrPerformanceApi.transitionCycle(id, { targetStatus, version }),
    onSuccess: () => { toast.success('绩效周期状态已流转'); invalidateAll(); },
    onError: (err) => toast.error(getErrorMessage(err, '状态流转失败')),
  });

  const calculateCycleMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrPerformanceApi.calculateCycle(id, version),
    onSuccess: () => { toast.success('绩效汇总分数已计算'); invalidateAll(); },
    onError: (err) => toast.error(getErrorMessage(err, '计算分数失败')),
  });

  const saveKrasMutation = useMutation({
    mutationFn: () => {
      if (!kraCycle) throw new Error('未选择考核周期');
      const kras = kraText
        .split('\n')
        .map((line) => line.trim())
        .filter(Boolean)
        .map((line) => {
          const [kraName, weightStr, description] = line.split(',');
          return {
            kraName: (kraName || '').trim(),
            weight: Number(weightStr) || 0,
            description: (description || '').trim() || undefined,
          };
        });
      return hrPerformanceApi.saveCycleKras(kraCycle.cycleId, {
        version: kraCycle.version ?? 0,
        kras,
      });
    },
    onSuccess: () => {
      toast.success('KRA 权重配置已保存');
      setKraCycle(null);
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存 KRA 权重失败')),
  });

  const calibrateMutation = useMutation({
    mutationFn: () => {
      if (!calCycle || !calForm.appraisalResultId) throw new Error('请填写结果ID');
      return hrPerformanceApi.calibrateCycle(calCycle.cycleId, {
        version: calCycle.version ?? 0,
        appraisalResultId: Number(calForm.appraisalResultId),
        resultVersion: Number(calForm.resultVersion) || 0,
        finalScore: Number(calForm.finalScore) || 0,
        grade: calForm.grade.trim() || 'A',
        reason: calForm.reason.trim() || '绩效校准',
      });
    },
    onSuccess: () => {
      toast.success('绩效校准结果已更新');
      setCalCycle(null);
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '执行绩效校准失败')),
  });

  const createPlanMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createTrainingPlan({
        planName: planForm.planName.trim(),
        planType: 'ANNUAL',
        year: Number(planForm.year) || new Date().getFullYear(),
        budget: Number(planForm.budget) || 0,
        deptId: planForm.deptId,
        description: planForm.description.trim() || undefined,
        status: 'DRAFT',
      }),
    onSuccess: () => {
      toast.success('培训计划已创建');
      setPlanOpen(false);
      setPlanForm({ planName: '', year: String(new Date().getFullYear()), budget: '50000', deptId: undefined, description: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建培训计划失败')),
  });

  const createCourseMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createTrainingCourse({
        courseCode: courseForm.courseCode.trim(),
        courseName: courseForm.courseName.trim(),
        mode: courseForm.mode,
        durationHours: Number(courseForm.durationHours) || 1,
        creditHours: Number(courseForm.durationHours) || 1,
        description: courseForm.description.trim() || undefined,
        status: 'ACTIVE',
      }),
    onSuccess: () => {
      toast.success('培训课程已创建');
      setCourseOpen(false);
      setCourseForm({ courseCode: '', courseName: '', mode: 'OFFLINE', durationHours: '4', description: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建课程失败')),
  });

  const createSessionMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createTrainingSession({
        courseId: Number(sessionForm.courseId),
        location: sessionForm.location.trim() || undefined,
        startTime: sessionForm.startTime.length === 16 ? `${sessionForm.startTime}:00` : sessionForm.startTime,
        endTime: sessionForm.endTime.length === 16 ? `${sessionForm.endTime}:00` : sessionForm.endTime,
        capacity: Number(sessionForm.capacity) || 30,
        remark: sessionForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('培训班期已创建');
      setSessionOpen(false);
      setSessionForm({ courseId: '', location: '', startTime: '', endTime: '', capacity: '30', remark: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建班期失败')),
  });

  const sessionActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: string }) => hrPerformanceApi.changeSessionStatus(id, action),
    onSuccess: () => { toast.success('班期状态已更新'); invalidateAll(); },
    onError: (err) => toast.error(getErrorMessage(err, '更新班期状态失败')),
  });

  const confirmRecoveryMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version: number }) => hrPerformanceApi.confirmTrainingRecovery(id, version),
    onSuccess: () => { toast.success('违约追偿单已确认'); invalidateAll(); },
    onError: (err) => toast.error(getErrorMessage(err, '确认追偿单失败')),
  });

  const createReviewMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createTalentReview({
        reviewName: reviewForm.reviewName.trim(),
        reviewYear: Number(reviewForm.reviewYear) || new Date().getFullYear(),
        cycleType: reviewForm.cycleType,
        scopeType: 'COMPANY',
        deadline: reviewForm.deadline || undefined,
      }),
    onSuccess: () => {
      toast.success('人才盘点项目已创建');
      setReviewOpen(false);
      setReviewForm({ reviewName: '', reviewYear: String(new Date().getFullYear()), cycleType: 'YEARLY', deadline: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建人才盘点失败')),
  });

  const publishReviewMutation = useMutation({
    mutationFn: (reviewId: number) => hrPerformanceApi.publishTalentReview(reviewId),
    onSuccess: () => { toast.success('人才盘点结果已发布'); invalidateAll(); },
    onError: (err) => toast.error(getErrorMessage(err, '发布失败')),
  });

  const createSuccessionMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createSuccessionPlan({
        planName: successionForm.planName.trim(),
        incumbentEmployeeId: successionForm.incumbentEmployeeId,
        riskLevel: successionForm.riskLevel,
        description: successionForm.description.trim() || undefined,
        keyRoleFlag: 1,
      }),
    onSuccess: () => {
      toast.success('继任者计划已创建');
      setSuccessionOpen(false);
      setSuccessionForm({ planName: '', incumbentEmployeeId: undefined, riskLevel: 'MEDIUM', description: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建继任计划失败')),
  });

  const createPoolMutation = useMutation({
    mutationFn: () =>
      hrPerformanceApi.createTalentPool({
        poolCode: poolForm.poolCode.trim(),
        poolName: poolForm.poolName.trim(),
        poolType: poolForm.poolType,
        description: poolForm.description.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('高潜人才池已创建');
      setPoolOpen(false);
      setPoolForm({ poolCode: '', poolName: '', poolType: 'HIGH_POTENTIAL', description: '' });
      invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建人才池失败')),
  });

  const cycleColumns = useMemo<DataTableColumn<HrAppraisalCycleVO>[]>(
    () => [
      { key: 'code', title: '周期编码', width: 130, render: (r) => r.cycleCode || `#${r.cycleId}` },
      { key: 'name', title: '绩效周期名称', render: (r) => <span className="font-medium">{r.cycleName}</span> },
      { key: 'type', title: '类型', width: 100, render: (r) => formatCycleTypeLabel(r.cycleType) },
      { key: 'period', title: '考核时段', render: (r) => `${formatDateText(r.startDate)} ~ ${formatDateText(r.endDate)}` },
      { key: 'cnt', title: '参评人数', width: 95, align: 'right', render: (r) => r.participantCount ?? 0 },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status, ACTIVE_AS_ONGOING).tone} dot>{statusMeta(r.status, ACTIVE_AS_ONGOING).label}</Badge> },
      {
        key: 'ops',
        title: '操作',
        width: 280,
        align: 'right',
        render: (r) => {
          const next = NEXT_CYCLE_STATUS[r.status];
          return (
            <div className="flex flex-wrap justify-end gap-1">
              {r.status === 'DRAFT' ? (
                <Button variant="outline" size="sm" onClick={() => setKraCycle(r)}>
                  KRA权重
                </Button>
              ) : null}
              {['SCORING', 'CALIBRATING'].includes(r.status) ? (
                <Button variant="outline" size="sm" onClick={() => calculateCycleMutation.mutate({ id: r.cycleId, version: r.version ?? 0 })}>
                  <IconCalculator className="size-3" stroke={1.75} />
                  算分
                </Button>
              ) : null}
              {r.status === 'CALIBRATING' ? (
                <Button variant="outline" size="sm" onClick={() => setCalCycle(r)}>
                  校准
                </Button>
              ) : null}
              {next ? (
                <Button variant="outline" size="sm" onClick={() => transitionCycleMutation.mutate({ id: r.cycleId, targetStatus: next.target, version: r.version ?? 0 })}>
                  <IconArrowRight className="size-3" stroke={1.75} />
                  {next.label}
                </Button>
              ) : null}
            </div>
          );
        },
      },
    ],
    [calculateCycleMutation, transitionCycleMutation],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="绩效、培训与人才盘点"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidateAll}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'appraisal' ? (
              <Button size="sm" onClick={() => setCycleOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建绩效周期
              </Button>
            ) : null}
            {activeTab === 'sessions' ? (
              <Button size="sm" onClick={() => setSessionOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建培训班期
              </Button>
            ) : null}
            {activeTab === 'talent' ? (
              <Button size="sm" onClick={() => setReviewOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建人才盘点
              </Button>
            ) : null}
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="appraisal">绩效周期与校准</TabsTrigger>
          <TabsTrigger value="reviews360">360 互评与在线考试</TabsTrigger>
          <TabsTrigger value="training">培训计划与课程库</TabsTrigger>
          <TabsTrigger value="sessions">开班与考试发证</TabsTrigger>
          <TabsTrigger value="recoveries">培训协议违约追偿</TabsTrigger>
          <TabsTrigger value="talent">人才盘点与九宫格</TabsTrigger>
          <TabsTrigger value="succession">继任者计划与人才池</TabsTrigger>
        </TabsList>

        <TabsContent value="appraisal" className="p-4">
          <DataTablePro columns={cycleColumns} data={cyclesQuery.data?.items ?? []} rowKey={(r) => r.cycleId} loading={cyclesQuery.isLoading} />
        </TabsContent>

        <TabsContent value="reviews360">
          <HrPerformanceGovTab />
        </TabsContent>

        <TabsContent value="training" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">年度培训计划</h3>
              <Button size="sm" variant="outline" onClick={() => setPlanOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建计划
              </Button>
            </div>
            <DataTablePro<HrTrainingPlanVO>
              columns={[
                { key: 'name', title: '计划名称', render: (r) => <span className="font-medium">{r.planName}</span> },
                { key: 'year', title: '年度', width: 80, render: (r) => r.year ?? '—' },
                { key: 'budget', title: '预算', width: 120, align: 'right', render: (r) => formatMoney(r.budget ?? r.budgetAmount) },
                { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={plansQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={plansQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">课程目录</h3>
              <Button size="sm" variant="outline" onClick={() => setCourseOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建课程
              </Button>
            </div>
            <DataTablePro<HrTrainingCourseVO>
              columns={[
                { key: 'name', title: '课程名称', render: (r) => <span className="font-medium">{r.courseName}</span> },
                { key: 'mode', title: '授课方式', width: 100, render: (r) => formatTrainingModeLabel(r.mode ?? r.deliveryMode) },
                { key: 'hrs', title: '学时', width: 75, align: 'right', render: (r) => r.durationHours ?? 0 },
                { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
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
              { key: 'code', title: '班期编码', width: 150, render: (r) => <span className="font-mono text-xs">{r.sessionNo || r.sessionCode || `#${r.id}`}</span> },
              { key: 'course', title: '关联课程', render: (r) => <span className="font-medium">{r.courseName || (r.courseId ? courseNameMap.get(r.courseId) : undefined) || r.sessionName || `课程 #${r.courseId ?? r.id}`}</span> },
              { key: 'loc', title: '地点 / 时段', render: (r) => (
                <div className="text-xs">
                  <div>{r.location || '未指定地点'}</div>
                  <div className="text-muted-foreground">{formatDateTimeText(r.startTime)} ~ {formatDateTimeText(r.endTime)}</div>
                </div>
              ) },
              { key: 'cap', title: '报名/容量', width: 100, align: 'right', render: (r) => `${r.enrolledCount ?? 0} / ${r.capacity ?? 0}` },
              { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              {
                key: 'ops',
                title: '操作',
                width: 140,
                align: 'right',
                render: (r) => (
                  <div className="flex justify-end gap-1">
                    {r.status === 'DRAFT' || r.status === 'PLANNED' ? (
                      <Button variant="outline" size="sm" onClick={() => sessionActionMutation.mutate({ id: r.id, action: 'publish' })}>发布</Button>
                    ) : null}
                    {r.status === 'PUBLISHED' || r.status === 'ENROLLING' || r.status === 'REGISTERING' ? (
                      <Button variant="outline" size="sm" onClick={() => sessionActionMutation.mutate({ id: r.id, action: 'start' })}>开班</Button>
                    ) : null}
                    {r.status === 'IN_PROGRESS' || r.status === 'ONGOING' ? (
                      <Button variant="outline" size="sm" onClick={() => sessionActionMutation.mutate({ id: r.id, action: 'complete' })}>结业</Button>
                    ) : null}
                  </div>
                ),
              },
            ]}
            data={sessionsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={sessionsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="recoveries" className="p-4">
          <DataTablePro<HrTrainingRecoveryVO>
            columns={[
              { key: 'no', title: '关联班期 / 单号', width: 150, render: (r) => <span className="font-mono text-xs">{r.sessionNo || r.recoveryNo || `#${r.recoveryId}`}</span> },
              { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{r.employeeName || '—'}</span> },
              { key: 'course', title: '培训项目', render: (r) => r.courseName || '—' },
              { key: 'cost', title: '核定追偿额', width: 120, align: 'right', render: (r) => formatMoney(Number(r.assessedAmount ?? r.trainingCost ?? 0)) },
              { key: 'rec', title: '已追回金额', width: 120, align: 'right', render: (r) => formatMoney(Number(r.collectedAmount ?? r.recoverableAmount ?? 0)) },
              { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              {
                key: 'ops',
                title: '操作',
                width: 100,
                align: 'right',
                render: (r) =>
                  r.status === 'DRAFT' ? (
                    <Button variant="outline" size="sm" onClick={() => confirmRecoveryMutation.mutate({ id: r.recoveryId, version: r.version ?? 0 })}>
                      <IconCheck className="size-3" stroke={1.75} />
                      确认
                    </Button>
                  ) : null,
              },
            ]}
            data={recoveriesQuery.data?.items ?? []}
            rowKey={(r) => r.recoveryId}
            loading={recoveriesQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="talent" className="p-4">
          <DataTablePro<HrTalentReviewVO>
            columns={[
              { key: 'code', title: '盘点编号', width: 150, render: (r) => <span className="font-mono text-xs">{r.reviewNo || r.reviewCode || `#${r.id}`}</span> },
              { key: 'name', title: '人才盘点项目', render: (r) => <span className="font-medium">{r.reviewName}</span> },
              { key: 'year', title: '年度', width: 85, render: (r) => r.reviewYear ?? '—' },
              { key: 'cycle', title: '盘点周期', width: 95, render: (r) => formatCycleTypeLabel(r.cycleType) },
              { key: 'deadline', title: '截止日期', width: 115, render: (r) => formatDateText(r.deadline) },
              { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
              {
                key: 'ops',
                title: '操作',
                width: 150,
                align: 'right',
                render: (r) => (
                  <div className="flex justify-end gap-1">
                    <Button variant="outline" size="sm" onClick={(e) => { e.stopPropagation(); setSelectedReviewId(r.id); }}>
                      九宫格
                    </Button>
                    {r.status !== 'PUBLISHED' && r.status !== 'ARCHIVED' ? (
                      <Button variant="outline" size="sm" onClick={(e) => { e.stopPropagation(); publishReviewMutation.mutate(r.id); }}>
                        <IconSend className="size-3" stroke={1.75} />
                        发布
                      </Button>
                    ) : null}
                  </div>
                ),
              },
            ]}
            data={reviewsQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={reviewsQuery.isLoading}
            onRowClick={(r) => setSelectedReviewId(r.id)}
          />
        </TabsContent>

        <TabsContent value="succession" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">关键岗位继任计划</h3>
              <Button size="sm" variant="outline" onClick={() => setSuccessionOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建计划
              </Button>
            </div>
            <DataTablePro<HrTalentSuccessionPlanVO>
              columns={[
                { key: 'pos', title: '继任计划', render: (r) => <span className="font-medium">{r.positionName || r.planName || `#${r.id}`}</span> },
                { key: 'risk', title: '风险等级', width: 95, render: (r) => <Badge tone={riskLevelMeta(r.riskLevel).tone}>{riskLevelMeta(r.riskLevel).label}</Badge> },
                { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
              ]}
              data={successionQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={successionQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">高潜人才池</h3>
              <Button size="sm" variant="outline" onClick={() => setPoolOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建人才池
              </Button>
            </div>
            <DataTablePro<HrTalentPoolVO>
              columns={[
                { key: 'name', title: '人才池名称', render: (r) => <span className="font-medium">{r.poolName}</span> },
                { key: 'type', title: '类型', width: 115, render: (r) => formatTalentPoolTypeLabel(r.poolType) },
                { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(r.status, ACTIVE_AS_ENABLED).tone}>{statusMeta(r.status, ACTIVE_AS_ENABLED).label}</Badge> },
              ]}
              data={poolsQuery.data?.items ?? []}
              rowKey={(r) => r.id}
              loading={poolsQuery.isLoading}
            />
          </div>
        </TabsContent>
      </Tabs>

      {/* 九宫格抽屉 */}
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
            {(() => {
              const rawCells = nineGridQuery.data?.cells;
              const normalized = Array.isArray(rawCells)
                ? rawCells.map((cell) => ({
                    key: cell.cellCode,
                    label: cell.label || cell.cellCode,
                    employees: Array.isArray(cell.employees) ? cell.employees : [],
                  }))
                : NINE_BOX_DEFS.map((def) => {
                    const record = (rawCells && typeof rawCells === 'object') ? rawCells : {};
                    const list = record[String(def.cell)] ?? [];
                    return {
                      key: String(def.cell),
                      label: def.label,
                      employees: Array.isArray(list) ? list : [],
                    };
                  });
              return normalized.map((cell) => (
                <Card key={cell.key} className="p-3">
                  <div className="mb-2 flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-foreground">{cell.label}</span>
                    <Badge tone={cell.employees.length > 0 ? 'info' : 'neutral'}>{cell.employees.length} 人</Badge>
                  </div>
                  <div className="space-y-1">
                    {cell.employees.map((emp) => (
                      <div key={`${cell.key}-${emp.employeeId}`} className="flex items-center justify-between rounded-[6px] bg-muted/50 px-2 py-1 text-xs">
                        <div className="min-w-0 truncate">
                          <span className="font-medium text-foreground">{emp.employeeName || `员工 #${emp.employeeId}`}</span>
                          {emp.deptName ? <span className="ml-1.5 text-muted-foreground">{emp.deptName}</span> : null}
                        </div>
                        {emp.performanceScore != null || emp.potentialScore != null ? (
                          <span className="ml-2 shrink-0 text-[11px] text-muted-foreground tabular-nums">
                            绩 {emp.performanceScore ?? '—'} / 潜 {emp.potentialScore ?? '—'}
                          </span>
                        ) : null}
                      </div>
                    ))}
                    {cell.employees.length === 0 ? (
                      <div className="py-2 text-center text-[11px] text-muted-foreground">暂无人员</div>
                    ) : null}
                  </div>
                </Card>
              ));
            })()}
          </div>
        )}
      </DetailDrawer>

      {/* 新建绩效周期 */}
      <Dialog open={kraCycle != null} onOpenChange={(o) => { if (!o) setKraCycle(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>配置 KRA 关键成果权重 · {kraCycle?.cycleName}</DialogTitle></DialogHeader>
          <div className="space-y-2 px-5 py-4 text-xs">
            <label className="text-muted-foreground">每行一条，格式：名称,权重(0~1，总和为1),说明</label>
            <Textarea rows={5} value={kraText} onChange={(e) => setKraText(e.target.value)} />
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setKraCycle(null)}>取消</Button>
            <Button size="sm" disabled={saveKrasMutation.isPending} onClick={() => saveKrasMutation.mutate()}>保存权重</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={calCycle != null} onOpenChange={(o) => { if (!o) setCalCycle(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>绩效结果校准 · {calCycle?.cycleName}</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">绩效结果 ID *</label>
                <Input type="number" value={calForm.appraisalResultId} onChange={(e) => setCalForm((p) => ({ ...p, appraisalResultId: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">结果版本号</label>
                <Input type="number" value={calForm.resultVersion} onChange={(e) => setCalForm((p) => ({ ...p, resultVersion: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">校准终分 *</label>
                <Input type="number" value={calForm.finalScore} onChange={(e) => setCalForm((p) => ({ ...p, finalScore: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">校准等级 *</label>
                <Input value={calForm.grade} onChange={(e) => setCalForm((p) => ({ ...p, grade: e.target.value }))} placeholder="S / A / B / C" />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">校准理由 *</label>
              <Textarea value={calForm.reason} onChange={(e) => setCalForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCalCycle(null)}>取消</Button>
            <Button size="sm" disabled={calibrateMutation.isPending} onClick={() => calibrateMutation.mutate()}>提交校准</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={cycleOpen} onOpenChange={setCycleOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建绩效考核周期</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">周期名称 *</label>
                <Input value={cycleForm.cycleName} onChange={(e) => setCycleForm((p) => ({ ...p, cycleName: e.target.value }))} placeholder="2026 Q4 季度绩效" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">周期类型</label>
                <Select value={cycleForm.cycleType} onValueChange={(v) => setCycleForm((p) => ({ ...p, cycleType: String(v ?? 'QUARTERLY') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="MONTHLY">月度</SelectItem>
                    <SelectItem value="QUARTERLY">季度</SelectItem>
                    <SelectItem value="HALF_YEARLY">半年度</SelectItem>
                    <SelectItem value="YEARLY">年度</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开始日期 *</label>
                <Input type="date" value={cycleForm.startDate} onChange={(e) => setCycleForm((p) => ({ ...p, startDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">结束日期 *</label>
                <Input type="date" value={cycleForm.endDate} onChange={(e) => setCycleForm((p) => ({ ...p, endDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">考核部门范围（留空则全公司）</label>
              <UnifiedOrgPicker
                mode="dept"
                multiple
                value={cycleForm.scopeDeptIds}
                onChange={(val) => setCycleForm((p) => ({ ...p, scopeDeptIds: Array.isArray(val) ? val : [] }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">说明</label>
              <Textarea value={cycleForm.remark} onChange={(e) => setCycleForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCycleOpen(false)}>取消</Button>
            <Button size="sm" disabled={!cycleForm.cycleName.trim() || createCycleMutation.isPending} onClick={() => createCycleMutation.mutate()}>保存周期</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建培训计划 */}
      <Dialog open={planOpen} onOpenChange={setPlanOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建年度培训计划</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">计划名称 *</label>
              <Input value={planForm.planName} onChange={(e) => setPlanForm((p) => ({ ...p, planName: e.target.value }))} />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">年度</label>
                <Input type="number" value={planForm.year} onChange={(e) => setPlanForm((p) => ({ ...p, year: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">预算金额（元）</label>
                <Input type="number" min={0} value={planForm.budget} onChange={(e) => setPlanForm((p) => ({ ...p, budget: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">负责部门</label>
              <UnifiedOrgPicker
                mode="dept"
                value={planForm.deptId}
                onChange={(val) => setPlanForm((p) => ({ ...p, deptId: typeof val === 'number' ? val : undefined }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setPlanOpen(false)}>取消</Button>
            <Button size="sm" disabled={!planForm.planName.trim() || createPlanMutation.isPending} onClick={() => createPlanMutation.mutate()}>保存计划</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建课程 */}
      <Dialog open={courseOpen} onOpenChange={setCourseOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建培训课程</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">课程编码 *</label>
                <Input value={courseForm.courseCode} onChange={(e) => setCourseForm((p) => ({ ...p, courseCode: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">课程名称 *</label>
                <Input value={courseForm.courseName} onChange={(e) => setCourseForm((p) => ({ ...p, courseName: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">授课方式</label>
                <Select value={courseForm.mode} onValueChange={(v) => setCourseForm((p) => ({ ...p, mode: String(v ?? 'OFFLINE') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="OFFLINE">线下集中</SelectItem>
                    <SelectItem value="ONLINE">线上直播/录播</SelectItem>
                    <SelectItem value="HYBRID">混合式</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">学时</label>
                <Input type="number" min={1} value={courseForm.durationHours} onChange={(e) => setCourseForm((p) => ({ ...p, durationHours: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCourseOpen(false)}>取消</Button>
            <Button size="sm" disabled={!courseForm.courseCode.trim() || !courseForm.courseName.trim() || createCourseMutation.isPending} onClick={() => createCourseMutation.mutate()}>保存课程</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建班期 */}
      <Dialog open={sessionOpen} onOpenChange={setSessionOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建培训班期</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">关联课程 *</label>
              <Select value={sessionForm.courseId} onValueChange={(v) => setSessionForm((p) => ({ ...p, courseId: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择课程" /></SelectTrigger>
                <SelectContent>
                  {(coursesQuery.data?.items ?? []).map((c) => <SelectItem key={c.id} value={String(c.id)}>{c.courseName}</SelectItem>)}
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开班时间 *</label>
                <Input type="datetime-local" value={sessionForm.startTime} onChange={(e) => setSessionForm((p) => ({ ...p, startTime: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">结业时间 *</label>
                <Input type="datetime-local" value={sessionForm.endTime} onChange={(e) => setSessionForm((p) => ({ ...p, endTime: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">地点</label>
                <Input value={sessionForm.location} onChange={(e) => setSessionForm((p) => ({ ...p, location: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">容量人数</label>
                <Input type="number" min={1} value={sessionForm.capacity} onChange={(e) => setSessionForm((p) => ({ ...p, capacity: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSessionOpen(false)}>取消</Button>
            <Button size="sm" disabled={!sessionForm.courseId || !sessionForm.startTime || !sessionForm.endTime || createSessionMutation.isPending} onClick={() => createSessionMutation.mutate()}>保存班期</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建人才盘点 */}
      <Dialog open={reviewOpen} onOpenChange={setReviewOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建人才盘点项目</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">盘点名称 *</label>
              <Input value={reviewForm.reviewName} onChange={(e) => setReviewForm((p) => ({ ...p, reviewName: e.target.value }))} placeholder="2026 年度关键人才盘点" />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">盘点年度</label>
                <Input type="number" value={reviewForm.reviewYear} onChange={(e) => setReviewForm((p) => ({ ...p, reviewYear: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">截止日期</label>
                <Input type="date" value={reviewForm.deadline} onChange={(e) => setReviewForm((p) => ({ ...p, deadline: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setReviewOpen(false)}>取消</Button>
            <Button size="sm" disabled={!reviewForm.reviewName.trim() || createReviewMutation.isPending} onClick={() => createReviewMutation.mutate()}>创建盘点</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建继任计划 */}
      <Dialog open={successionOpen} onOpenChange={setSuccessionOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建关键岗位继任计划</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">计划名称 *</label>
              <Input value={successionForm.planName} onChange={(e) => setSuccessionForm((p) => ({ ...p, planName: e.target.value }))} />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">现任员工</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={successionForm.incumbentEmployeeId}
                  onChange={(val) => setSuccessionForm((p) => ({ ...p, incumbentEmployeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">离职风险等级</label>
                <Select value={successionForm.riskLevel} onValueChange={(v) => setSuccessionForm((p) => ({ ...p, riskLevel: String(v ?? 'MEDIUM') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="LOW">低</SelectItem>
                    <SelectItem value="MEDIUM">中</SelectItem>
                    <SelectItem value="HIGH">高</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSuccessionOpen(false)}>取消</Button>
            <Button size="sm" disabled={!successionForm.planName.trim() || createSuccessionMutation.isPending} onClick={() => createSuccessionMutation.mutate()}>保存计划</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建人才池 */}
      <Dialog open={poolOpen} onOpenChange={setPoolOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建高潜人才池</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">人才池编码 *</label>
                <Input value={poolForm.poolCode} onChange={(e) => setPoolForm((p) => ({ ...p, poolCode: e.target.value }))} placeholder="HIPO-2026" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">人才池名称 *</label>
                <Input value={poolForm.poolName} onChange={(e) => setPoolForm((p) => ({ ...p, poolName: e.target.value }))} placeholder="核心管理后备池" />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">描述</label>
              <Textarea value={poolForm.description} onChange={(e) => setPoolForm((p) => ({ ...p, description: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setPoolOpen(false)}>取消</Button>
            <Button size="sm" disabled={!poolForm.poolCode.trim() || !poolForm.poolName.trim() || createPoolMutation.isPending} onClick={() => createPoolMutation.mutate()}>保存人才池</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
