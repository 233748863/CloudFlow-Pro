import * as React from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconUserCheck,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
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
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  getStatusMeta,
  oaRiskApi,
  type BadgeTone as OaBadgeTone,
  type RiskAlertVO,
  type StatusMeta,
} from '@/services/oa/common';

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

export default function RiskAlertCenterPage() {
  const [searchParams] = useSearchParams();
  const queryClient = useQueryClient();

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
    placeholderData: (prev) => prev,
  });

  const [selectedRisk, setSelectedRisk] = React.useState<RiskAlertVO | null>(null);

  // 支持顶部预警气泡携带 ?alertId=xxx 直达展开对应告警抽屉
  const urlAlertId = searchParams.get('alertId');
  React.useEffect(() => {
    if (!urlAlertId || !riskListQuery.data?.items) return;
    const numericId = Number(urlAlertId);
    const matched = riskListQuery.data.items.find((item) => item.id === numericId);
    if (matched) {
      setSelectedRisk(matched);
    }
  }, [urlAlertId, riskListQuery.data]);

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
      if (!Number.isFinite(uid) || uid <= 0) throw new Error('请选择有效的责任人');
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
            <div className="font-mono text-muted-foreground">#{row.businessId}</div>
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

  const stats = riskStatsQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="全域风险告警中心"
        badge={<Badge tone="danger">高危 {stats?.highCount ?? 0}</Badge>}
        actions={
          <>
            <Button
              variant="outline"
              size="sm"
              onClick={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'risk'] })}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => setRiskCreateOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              人工登记预警
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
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
                    {RISK_LEVEL_OPTIONS.find((o) => o.value === riskLevelFilter)?.label ?? '全部等级'}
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
                    {RISK_STATUS_OPTIONS.find((o) => o.value === riskStatusFilter)?.label ?? '全部状态'}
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
          emptyDescription="当前运行平稳，无待处理风控告警"
          className="min-h-0 flex-1"
        />
      </div>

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
                  RISK_LEVEL_META[(selectedRisk.riskLevel || 'MEDIUM').toUpperCase()]?.tone ?? 'neutral'
                }
              >
                {RISK_LEVEL_META[(selectedRisk.riskLevel || 'MEDIUM').toUpperCase()]?.label ??
                  selectedRisk.riskLevel}
              </Badge>
              <Badge
                tone={toUiTone(getStatusMeta(selectedRisk.riskStatus || 'OPEN', RISK_STATUS_META).tone)}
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
                <div className="mt-1 font-medium text-foreground">{selectedRisk.riskSource || '-'}</div>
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
                <div className="text-muted-foreground">关联业务号</div>
                <div className="mt-1 font-mono text-foreground">{selectedRisk.businessId ?? '-'}</div>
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

      <Dialog open={riskCreateOpen} onOpenChange={setRiskCreateOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>人工登记风控预警</DialogTitle>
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
                  <SelectValue>{RISK_LEVEL_META[riskForm.riskLevel]?.label ?? '中危'}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="HIGH">高危</SelectItem>
                  <SelectItem value="MEDIUM">中危</SelectItem>
                  <SelectItem value="LOW">低危</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">风险编码（选填）</label>
              <Input
                placeholder="留空自动生成"
                value={riskForm.riskCode}
                onChange={(e) => setRiskForm({ ...riskForm, riskCode: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">初始责任人（选填）</label>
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
            <Button disabled={createRiskMutation.isPending} onClick={() => createRiskMutation.mutate()}>
              提交登记
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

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
            <div className="space-y-1">
              <label className="font-medium text-foreground">责任人 *</label>
              <UnifiedOrgPicker
                mode="user"
                value={assignForm.ownerId ? Number(assignForm.ownerId) : undefined}
                selectedLabel={assignForm.ownerName}
                onChange={(val, items) => {
                  const picked = items[0];
                  setAssignForm({
                    ...assignForm,
                    ownerId: typeof val === 'number' ? String(val) : '',
                    ownerName: picked?.name ?? '',
                  });
                }}
                placeholder="搜索并选择风控责任人"
              />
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
            <Button disabled={assignRiskMutation.isPending} onClick={() => assignRiskMutation.mutate()}>
              确认指派
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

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
