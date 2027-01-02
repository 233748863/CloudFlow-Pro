import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconActivity,
  IconMapPin,
  IconPlus,
  IconQrcode,
  IconRefresh,
  IconSchool,
  IconTargetArrow,
  IconTimeline,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { toast } from '@/components/ui/toast';
import { v2DepthApi, type LmsCourseVO, type OkrObjectiveNodeVO } from '@/services/v2Depth';
import { getErrorMessage } from '@/utils/errorMessage';

type TabKey = 'gantt' | 'okr' | 'lms' | 'mining' | 'field';

export default function V2DepthWorkspacePage({ defaultTab = 'gantt' }: { defaultTab?: TabKey } = {}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = React.useState<TabKey>(defaultTab);
  const [projectIdInput, setProjectIdInput] = React.useState('1');
  const [okrCycle, setOkrCycle] = React.useState('2027-Q1');
  const [miningProcessKey, setMiningProcessKey] = React.useState('');

  // OKR dialog
  const [okrOpen, setOkrOpen] = React.useState(false);
  const [okrForm, setOkrForm] = React.useState({ levelType: 'COMPANY', title: '', description: '' });
  const [krTargetObjId, setKrTargetObjId] = React.useState<number | null>(null);
  const [krForm, setKrForm] = React.useState({ title: '', targetValue: '100', metricUnit: '%', weightPct: '50' });

  // LMS exam modal with anti-cheat visibility listener
  const [examCourse, setExamCourse] = React.useState<LmsCourseVO | null>(null);
  const [examAnswers, setExamAnswers] = React.useState<Record<string, string>>({});
  const [tabSwitches, setTabSwitches] = React.useState(0);

  // Mobile field ops state
  const [scanCode, setScanCode] = React.useState('');
  const [stocktakeIdInput, setStocktakeIdInput] = React.useState('');
  const [scannedAsset, setScannedAsset] = React.useState<{
    assetId: number;
    assetCode: string;
    assetName: string;
    status: string;
    location?: string;
    custodianName?: string;
  } | null>(null);
  const [checkinForm, setCheckinForm] = React.useState({
    customerId: '',
    visitType: 'ONSITE_DEMO',
    latitude: '31.205100',
    longitude: '121.602200',
    address: '',
    visitSummary: '',
    nextStep: '',
  });

  React.useEffect(() => {
    if (!examCourse) return;
    const onVis = () => {
      if (document.hidden) {
        setTabSwitches((c) => c + 1);
      }
    };
    document.addEventListener('visibilitychange', onVis);
    return () => document.removeEventListener('visibilitychange', onVis);
  }, [examCourse]);

  const parsedProjectId = Number(projectIdInput) > 0 ? Number(projectIdInput) : 1;

  const ganttQuery = useQuery({
    queryKey: ['v2', 'gantt', parsedProjectId],
    queryFn: () => v2DepthApi.getProjectGanttCpm(parsedProjectId),
    enabled: tab === 'gantt',
  });
  const workloadQuery = useQuery({
    queryKey: ['v2', 'workload', parsedProjectId],
    queryFn: () => v2DepthApi.getProjectWorkload(parsedProjectId),
    enabled: tab === 'gantt',
  });
  const okrQuery = useQuery({
    queryKey: ['v2', 'okr', okrCycle],
    queryFn: () => v2DepthApi.getOkrTree(okrCycle),
    enabled: tab === 'okr',
  });
  const lmsQuery = useQuery({
    queryKey: ['v2', 'lms-courses'],
    queryFn: () => v2DepthApi.listLmsCourses(),
    enabled: tab === 'lms',
  });
  const enrollmentsQuery = useQuery({
    queryKey: ['v2', 'lms-enrollments'],
    queryFn: () => v2DepthApi.listMyLmsEnrollments(),
    enabled: tab === 'lms',
  });
  const miningQuery = useQuery({
    queryKey: ['v2', 'mining', miningProcessKey],
    queryFn: () => v2DepthApi.getWorkflowDfg({ processKey: miningProcessKey.trim() || undefined, days: 60 }),
    enabled: tab === 'mining',
  });
  const checkinsQuery = useQuery({
    queryKey: ['v2', 'field-checkins'],
    queryFn: () => v2DepthApi.listCrmFieldCheckins(),
    enabled: tab === 'field',
  });

  const createOkrMut = useMutation({
    mutationFn: () =>
      v2DepthApi.createOkrObjective({
        cycleName: okrCycle,
        levelType: okrForm.levelType,
        title: okrForm.title.trim(),
        description: okrForm.description.trim() || undefined,
      }),
    onSuccess: async () => {
      toast.success('OKR 目标已创建');
      setOkrOpen(false);
      setOkrForm({ levelType: 'COMPANY', title: '', description: '' });
      await queryClient.invalidateQueries({ queryKey: ['v2', 'okr'] });
    },
    onError: (e) => toast.error(getErrorMessage(e, '创建 OKR 失败')),
  });

  const addKrMut = useMutation({
    mutationFn: () =>
      v2DepthApi.addOkrKr(krTargetObjId!, {
        title: krForm.title.trim(),
        metricUnit: krForm.metricUnit,
        targetValue: Number(krForm.targetValue),
        weightPct: Number(krForm.weightPct),
      }),
    onSuccess: async () => {
      toast.success('关键结果已添加');
      setKrTargetObjId(null);
      setKrForm({ title: '', targetValue: '100', metricUnit: '%', weightPct: '50' });
      await queryClient.invalidateQueries({ queryKey: ['v2', 'okr'] });
    },
    onError: (e) => toast.error(getErrorMessage(e, '添加 KR 失败')),
  });

  const submitExamMut = useMutation({
    mutationFn: () => v2DepthApi.submitLmsExam(examCourse!.courseId, examAnswers, tabSwitches),
    onSuccess: async (res) => {
      if (res.passed) {
        toast.success(`${res.message}（得分 ${res.score}）`);
      } else {
        toast.error(`${res.message}（得分 ${res.score}）`);
      }
      setExamCourse(null);
      setExamAnswers({});
      setTabSwitches(0);
      await queryClient.invalidateQueries({ queryKey: ['v2', 'lms-enrollments'] });
    },
    onError: (e) => toast.error(getErrorMessage(e, '提交考试失败')),
  });

  const lookupAssetMut = useMutation({
    mutationFn: () => v2DepthApi.lookupAssetByCode(scanCode.trim()),
    onSuccess: (asset) => {
      setScannedAsset(asset);
      toast.success(`已识别资产：${asset.assetName}`);
    },
    onError: (e) => toast.error(getErrorMessage(e, '资产编码未找到')),
  });

  const scanCheckMut = useMutation({
    mutationFn: () =>
      v2DepthApi.scanAssetStocktake(Number(stocktakeIdInput), {
        assetCode: scannedAsset?.assetCode || scanCode.trim(),
        checkResult: 'MATCHED',
        actualLocation: scannedAsset?.location,
        remark: '移动端扫码盘点确认',
      }),
    onSuccess: () => toast.success('盘点扫码结果已提交'),
    onError: (e) => toast.error(getErrorMessage(e, '提交盘点失败')),
  });

  const checkinMut = useMutation({
    mutationFn: () =>
      v2DepthApi.createCrmFieldCheckin({
        customerId: Number(checkinForm.customerId),
        visitType: checkinForm.visitType,
        latitude: Number(checkinForm.latitude),
        longitude: Number(checkinForm.longitude),
        address: checkinForm.address.trim() || undefined,
        visitSummary: checkinForm.visitSummary.trim() || undefined,
        nextStep: checkinForm.nextStep.trim() || undefined,
      }),
    onSuccess: async () => {
      toast.success('外勤签到已同步至客户时间轴');
      setCheckinForm((p) => ({ ...p, visitSummary: '', nextStep: '' }));
      await queryClient.invalidateQueries({ queryKey: ['v2', 'field-checkins'] });
    },
    onError: (e) => toast.error(getErrorMessage(e, '外勤签到失败')),
  });

  const locateBrowserGps = () => {
    if (!navigator.geolocation) {
      toast.error('当前浏览器不支持定位服务');
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setCheckinForm((p) => ({
          ...p,
          latitude: pos.coords.latitude.toFixed(6),
          longitude: pos.coords.longitude.toFixed(6),
        }));
        toast.success('已获取当前 GPS 经纬度');
      },
      () => toast.error('定位授权失败，可手动填写坐标'),
    );
  };

  const renderOkrNode = (node: OkrObjectiveNodeVO, depth = 0): React.ReactNode => (
    <div key={node.objectiveId} className="rounded-md border border-border bg-card p-3" style={{ marginLeft: depth * 20 }}>
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Badge tone={node.levelType === 'COMPANY' ? 'info' : node.levelType === 'DEPT' ? 'warning' : 'neutral'}>{node.levelType}</Badge>
          <span className="font-medium text-sm">{node.title}</span>
          <Badge tone={node.status === 'AT_RISK' ? 'danger' : node.status === 'COMPLETED' ? 'success' : 'info'}>
            进度 {node.progressPct}% · 信心 {node.confidenceScore}/10
          </Badge>
        </div>
        <Button size="xs" variant="outline" onClick={() => setKrTargetObjId(node.objectiveId)}>
          <IconPlus className="size-3" />
          添加 KR
        </Button>
      </div>
      {(node.keyResults?.length ?? 0) > 0 && (
        <div className="mt-2 space-y-1 border-t border-border pt-2 text-xs">
          {node.keyResults.map((kr) => (
            <div key={kr.krId} className="flex items-center justify-between">
              <span>KR: {kr.title}（{kr.currentValue} / {kr.targetValue} {kr.metricUnit} · 权重 {kr.weightPct}%）</span>
              <Badge tone={kr.progressPct >= 100 ? 'success' : 'neutral'}>{kr.progressPct}%</Badge>
            </div>
          ))}
        </div>
      )}
      {(node.children?.length ?? 0) > 0 && (
        <div className="mt-2 space-y-2">{node.children.map((c) => renderOkrNode(c, depth + 1))}</div>
      )}
    </div>
  );

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="V2 深度能力与现场移动中心"
        subtitle="项目甘特关键路径与负载、三层 OKR 对齐、LMS 在线学习防切屏考试、流程挖掘 DFG 与移动扫码外勤"
        actions={
          <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['v2'] })}>
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
        filterBar={
          <div className="flex flex-wrap gap-1.5">
            <Button size="sm" variant={tab === 'gantt' ? 'default' : 'outline'} onClick={() => setTab('gantt')}>
              <IconTimeline className="size-3.5" />
              甘特 CPM 与负载
            </Button>
            <Button size="sm" variant={tab === 'okr' ? 'default' : 'outline'} onClick={() => setTab('okr')}>
              <IconTargetArrow className="size-3.5" />
              三层 OKR
            </Button>
            <Button size="sm" variant={tab === 'lms' ? 'default' : 'outline'} onClick={() => setTab('lms')}>
              <IconSchool className="size-3.5" />
              LMS 学习考试
            </Button>
            <Button size="sm" variant={tab === 'mining' ? 'default' : 'outline'} onClick={() => setTab('mining')}>
              <IconActivity className="size-3.5" />
              流程挖掘 DFG
            </Button>
            <Button size="sm" variant={tab === 'field' ? 'default' : 'outline'} onClick={() => setTab('field')}>
              <IconQrcode className="size-3.5" />
              移动扫码与外勤
            </Button>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-4">
        {tab === 'gantt' && (
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <span className="text-xs text-muted-foreground">项目 ID：</span>
              <Input className="w-32" value={projectIdInput} onChange={(e) => setProjectIdInput(e.target.value)} />
            </div>
            <KpiBoard
              items={[
                { id: 'dur', label: '关键路径工期(天)', value: ganttQuery.data?.criticalDurationDays ?? 0, tone: 'info' },
                { id: 'crit', label: '关键任务数', value: ganttQuery.data?.criticalPathTaskIds?.length ?? 0, tone: 'danger' },
                { id: 'hrs', label: '计划总工时(h)', value: workloadQuery.data?.totalPlannedHours ?? 0, tone: 'default' },
                { id: 'ov', label: '超载成员数(>160h)', value: workloadQuery.data?.overloadedMemberCount ?? 0, tone: 'warning' },
              ]}
            />
            <div className="space-y-1.5 rounded-md border border-border bg-card p-3">
              <div className="text-xs font-semibold">甘特图排期条（红色高亮为关键路径，总浮动为 0 天）</div>
              {(ganttQuery.data?.tasks ?? []).length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">该项目暂无 WBS 排期任务</div>
              ) : (
                (ganttQuery.data?.tasks ?? []).map((t) => {
                  const totalSpan = Math.max(1, ganttQuery.data?.criticalDurationDays ?? 1);
                  const leftPct = Math.min(95, (t.earlyStartDay / totalSpan) * 100);
                  const widthPct = Math.max(4, (Math.max(1, t.durationDays) / totalSpan) * 100);
                  return (
                    <div key={t.taskId} className="grid grid-cols-12 items-center gap-2 text-xs">
                      <div className="col-span-4 truncate font-medium">
                        {t.subject} <span className="text-muted-foreground">({t.assigneeName || '未分配'})</span>
                      </div>
                      <div className="col-span-6 h-5 rounded bg-muted/50 relative overflow-hidden">
                        <div
                          className={`h-full rounded ${t.critical ? 'bg-destructive/80' : 'bg-primary/70'}`}
                          style={{ marginLeft: `${leftPct}%`, width: `${Math.min(100 - leftPct, widthPct)}%` }}
                        />
                      </div>
                      <div className="col-span-2 text-right font-mono text-[11px] text-muted-foreground">
                        {t.durationDays}d · 浮动 {t.totalFloatDays}d
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </div>
        )}

        {tab === 'okr' && (
          <div className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <Input className="w-40" value={okrCycle} onChange={(e) => setOkrCycle(e.target.value)} placeholder="周期如 2027-Q1" />
              <Button size="sm" onClick={() => setOkrOpen(true)}>
                <IconPlus className="size-3.5" />
                新建 OKR 目标
              </Button>
            </div>
            {(okrQuery.data ?? []).length === 0 ? (
              <div className="rounded-md border border-dashed border-border p-8 text-center text-xs text-muted-foreground">
                当前周期暂无 OKR 目标，点击右上角创建公司/部门/个人目标并对齐关键结果
              </div>
            ) : (
              <div className="space-y-2">{(okrQuery.data ?? []).map((n) => renderOkrNode(n))}</div>
            )}
          </div>
        )}

        {tab === 'lms' && (
          <div className="space-y-3">
            <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
              {(lmsQuery.data ?? []).length === 0 ? (
                <div className="col-span-2 rounded-md border border-dashed border-border p-8 text-center text-xs text-muted-foreground">
                  暂无已发布在线学习课程，可通过接口 POST /hr/lms/courses 发布课程与客观题库
                </div>
              ) : (
                (lmsQuery.data ?? []).map((c) => {
                  const en = (enrollmentsQuery.data ?? []).find((e) => e.courseId === c.courseId);
                  return (
                    <div key={c.courseId} className="rounded-md border border-border bg-card p-3 text-xs">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold text-sm">{c.title}</span>
                        <Badge tone={en?.passed ? 'success' : c.mandatory ? 'warning' : 'info'}>
                          {en?.passed ? `已通过 (${en.examScore}分)` : c.mandatory ? '必修' : c.category}
                        </Badge>
                      </div>
                      <div className="mt-1 text-muted-foreground">
                        讲师：{c.instructor || '内部讲师'} · 学时 {c.durationMinutes} 分钟 · 及格线 {c.passScore} 分
                      </div>
                      <div className="mt-2 flex justify-end">
                        <Button size="xs" onClick={() => { setExamCourse(c); setExamAnswers({}); setTabSwitches(0); }}>
                          进入随堂考核
                        </Button>
                      </div>
                    </div>
                  );
                })
              )}
            </div>
          </div>
        )}

        {tab === 'mining' && (
          <div className="space-y-3">
            <div className="flex items-center gap-2">
              <Input
                className="w-64"
                value={miningProcessKey}
                onChange={(e) => setMiningProcessKey(e.target.value)}
                placeholder="筛选流程 Key（留空统计全租户）"
              />
            </div>
            <KpiBoard
              items={[
                { id: 'inst', label: '分析实例总数', value: miningQuery.data?.totalInstances ?? 0, tone: 'info' },
                { id: 'cyc', label: '平均端到端耗时(分)', value: miningQuery.data?.avgCycleTimeMinutes ?? 0, tone: 'default' },
                { id: 'rew', label: '返工率(%)', value: `${miningQuery.data?.reworkRatePct ?? 0}%`, tone: 'warning' },
                { id: 'bot', label: '首要瓶颈节点', value: miningQuery.data?.topBottleneckNodeName || '暂无', tone: 'danger' },
              ]}
            />
            <div className="rounded-md border border-border bg-card p-3 text-xs space-y-1.5">
              <div className="font-semibold">审批节点耗时与瓶颈排行（按 P95 耗时与超时/驳回加权）</div>
              {(miningQuery.data?.nodes ?? []).map((n) => (
                <div key={n.nodeKey} className="flex items-center justify-between border-b border-border/50 py-1.5">
                  <div>
                    <span className="font-medium">{n.nodeName}</span>
                    <span className="ml-2 font-mono text-muted-foreground">{n.nodeKey}</span>
                  </div>
                  <div className="font-mono text-muted-foreground">
                    执行 {n.executionCount} 次 · 均值 {n.avgDurationMinutes}m · P95 {n.p95DurationMinutes}m · 驳回率 {n.rejectRatePct}%
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {tab === 'field' && (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            <div className="space-y-3 rounded-md border border-border bg-card p-4 text-xs">
              <div className="flex items-center gap-2 text-sm font-semibold">
                <IconQrcode className="size-4" />
                移动端资产二维码扫码盘点
              </div>
              <div className="flex gap-2">
                <Input
                  placeholder="扫码或输入资产编码 (如 CF-ASSET:ZC-001)"
                  value={scanCode}
                  onChange={(e) => setScanCode(e.target.value)}
                />
                <Button size="sm" onClick={() => lookupAssetMut.mutate()}>识别</Button>
              </div>
              {scannedAsset && (
                <div className="rounded border border-border bg-muted/40 p-2.5 space-y-1">
                  <div className="font-medium">{scannedAsset.assetName} ({scannedAsset.assetCode})</div>
                  <div className="text-muted-foreground">状态：{scannedAsset.status} · 位置：{scannedAsset.location || '-'} · 保管人：{scannedAsset.custodianName || '-'}</div>
                </div>
              )}
              <div className="flex gap-2">
                <Input placeholder="盘点计划 ID" value={stocktakeIdInput} onChange={(e) => setStocktakeIdInput(e.target.value)} />
                <Button size="sm" disabled={!stocktakeIdInput || !scanCode} onClick={() => scanCheckMut.mutate()}>确认盘点相符</Button>
              </div>
            </div>

            <div className="space-y-3 rounded-md border border-border bg-card p-4 text-xs">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2 text-sm font-semibold">
                  <IconMapPin className="size-4" />
                  CRM 结构化外勤拜访签到
                </div>
                <Button size="xs" variant="outline" onClick={locateBrowserGps}>定位当前 GPS</Button>
              </div>
              <div className="grid grid-cols-2 gap-2">
                <Input placeholder="客户 ID" value={checkinForm.customerId} onChange={(e) => setCheckinForm((p) => ({ ...p, customerId: e.target.value }))} />
                <Input placeholder="拜访类型(ONSITE_DEMO)" value={checkinForm.visitType} onChange={(e) => setCheckinForm((p) => ({ ...p, visitType: e.target.value }))} />
                <Input placeholder="纬度" value={checkinForm.latitude} onChange={(e) => setCheckinForm((p) => ({ ...p, latitude: e.target.value }))} />
                <Input placeholder="经度" value={checkinForm.longitude} onChange={(e) => setCheckinForm((p) => ({ ...p, longitude: e.target.value }))} />
                <Input className="col-span-2" placeholder="现场地址" value={checkinForm.address} onChange={(e) => setCheckinForm((p) => ({ ...p, address: e.target.value }))} />
                <Input className="col-span-2" placeholder="结构化拜访纪要" value={checkinForm.visitSummary} onChange={(e) => setCheckinForm((p) => ({ ...p, visitSummary: e.target.value }))} />
                <Input className="col-span-2" placeholder="下一步行动计划" value={checkinForm.nextStep} onChange={(e) => setCheckinForm((p) => ({ ...p, nextStep: e.target.value }))} />
              </div>
              <Button size="sm" disabled={!checkinForm.customerId || checkinMut.isPending} onClick={() => checkinMut.mutate()}>
                提交外勤签到并同步客户时间轴
              </Button>
              {(checkinsQuery.data?.length ?? 0) > 0 && (
                <div className="border-t border-border pt-2 space-y-1">
                  {(checkinsQuery.data ?? []).slice(0, 5).map((c) => (
                    <div key={c.checkinId} className="flex items-center justify-between text-[11px] text-muted-foreground">
                      <span>{c.customerName} · {c.visitType} · {c.address || `${c.latitude},${c.longitude}`}</span>
                      <Badge tone={c.geofenceValid ? 'success' : 'warning'}>{c.geofenceValid ? '围栏内' : '偏离'}</Badge>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      <Dialog open={okrOpen} onOpenChange={setOkrOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader><DialogTitle>新建 OKR 目标 ({okrCycle})</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <Input placeholder="层级: COMPANY / DEPT / PERSONAL" value={okrForm.levelType} onChange={(e) => setOkrForm((p) => ({ ...p, levelType: e.target.value }))} />
            <Input placeholder="目标标题" value={okrForm.title} onChange={(e) => setOkrForm((p) => ({ ...p, title: e.target.value }))} />
            <Input placeholder="目标说明" value={okrForm.description} onChange={(e) => setOkrForm((p) => ({ ...p, description: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setOkrOpen(false)}>取消</Button>
            <Button disabled={createOkrMut.isPending} onClick={() => createOkrMut.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(krTargetObjId)} onOpenChange={(o) => { if (!o) setKrTargetObjId(null); }}>
        <DialogContent className="max-w-md">
          <DialogHeader><DialogTitle>新增关键结果 (KR)</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <Input placeholder="关键结果描述" value={krForm.title} onChange={(e) => setKrForm((p) => ({ ...p, title: e.target.value }))} />
            <div className="grid grid-cols-3 gap-2">
              <Input type="number" placeholder="目标值" value={krForm.targetValue} onChange={(e) => setKrForm((p) => ({ ...p, targetValue: e.target.value }))} />
              <Input placeholder="单位" value={krForm.metricUnit} onChange={(e) => setKrForm((p) => ({ ...p, metricUnit: e.target.value }))} />
              <Input type="number" placeholder="权重%" value={krForm.weightPct} onChange={(e) => setKrForm((p) => ({ ...p, weightPct: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setKrTargetObjId(null)}>取消</Button>
            <Button disabled={addKrMut.isPending} onClick={() => addKrMut.mutate()}>添加</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(examCourse)} onOpenChange={(o) => { if (!o) setExamCourse(null); }}>
        <DialogContent className="max-w-xl">
          <DialogHeader>
            <DialogTitle>随堂在线考核 — {examCourse?.title}</DialogTitle>
            <DialogDescription>防切屏监控已开启：当前切屏次数 {tabSwitches}（超过 3 次成绩自动作废）</DialogDescription>
          </DialogHeader>
          <div className="max-h-80 space-y-3 overflow-y-auto py-2 text-xs">
            {(examCourse?.questions ?? []).map((q, i) => (
              <div key={q.questionId} className="rounded border border-border p-2.5 space-y-1.5">
                <div className="font-medium">{i + 1}. {q.prompt} ({q.points}分)</div>
                <div className="flex flex-wrap gap-2">
                  {(q.options ?? []).map((opt) => {
                    const code = opt.split('.')[0]?.trim() || opt;
                    const selected = examAnswers[q.questionId] === code;
                    return (
                      <Button
                        key={opt}
                        size="xs"
                        variant={selected ? 'default' : 'outline'}
                        onClick={() => setExamAnswers((p) => ({ ...p, [q.questionId]: code }))}
                      >
                        {opt}
                      </Button>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setExamCourse(null)}>退出</Button>
            <Button disabled={submitExamMut.isPending} onClick={() => submitExamMut.mutate()}>交卷判分</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
