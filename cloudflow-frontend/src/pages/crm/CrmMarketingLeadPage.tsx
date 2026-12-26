import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBolt,
  IconCheck,
  IconFlame,
  IconGitBranch,
  IconLayoutColumns,
  IconLayoutGrid,
  IconList,
  IconSpeakerphone,
  IconPhone,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSparkles,
  IconTransform,
  IconTrendingUp,
  IconUsers,
  IconX,
} from '@tabler/icons-react';
import {
  convertCrmLead,
  createCrmCampaign,
  createCrmLead,
  listCrmAssignmentRules,
  listCrmCampaigns,
  listCrmLeadScoreRules,
  listCrmLeads,
  qualifyCrmLead,
  revealCrmLeadSensitive,
  saveCrmAssignmentRule,
  saveCrmLeadScoreRule,
  type CrmAssignmentRuleVO,
  type CrmCampaignVO,
  type CrmLeadPayload,
  type CrmLeadScoreRuleVO,
  type CrmLeadVO,
} from '@/services/crm/leads';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import {
  COMMON_STATUS_LABELS,
  CRM_ASSIGN_MODE_LABELS,
  CRM_CAMPAIGN_TYPE_LABELS,
  CRM_CHANNEL_LABELS,
  CRM_SCORE_FIELD_LABELS,
  CRM_SCORE_OPERATOR_LABELS,
  CRM_SOURCE_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { SensitiveRevealText } from '@/components/ui/sensitive-reveal';
import { Pagination } from '@/components/ui/pagination';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { CompactBreakdown, type BreakdownSegment } from '@/components/ui/compact-breakdown';
import { DecisionInbox, type DecisionInboxItem } from '@/components/ui/decision-inbox';
import { AgentCrew, type CrewHandoff, type CrewNode } from '@/components/ui/agent-crew';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';

const leadStatusMeta: Record<string, { label: string; tone: BadgeTone; bar: string }> = {
  NEW: { label: '新建', tone: 'info', bar: 'from-blue-500 to-sky-400' },
  FOLLOWING: { label: '跟进中', tone: 'warning', bar: 'from-amber-500 to-orange-400' },
  CONTACTED: { label: '已联系', tone: 'warning', bar: 'from-amber-500 to-orange-400' },
  QUALIFIED: { label: '已确认', tone: 'success', bar: 'from-emerald-500 to-teal-400' },
  DISQUALIFIED: { label: '已淘汰', tone: 'danger', bar: 'from-rose-500 to-red-400' },
  CONVERTED: { label: '已转化', tone: 'purple', bar: 'from-violet-500 to-indigo-400' },
  CLOSED: { label: '已关闭', tone: 'neutral', bar: 'from-slate-400 to-slate-300' },
};

const SOURCE_STYLE: Record<string, { color: string; tone: BadgeTone }> = {
  REFERRAL: { color: '#10B981', tone: 'success' },
  EVENT: { color: '#8B5CF6', tone: 'purple' },
  CHANNEL: { color: '#3B82F6', tone: 'info' },
  ADS: { color: '#F59E0B', tone: 'warning' },
  WEBSITE: { color: '#06B6D4', tone: 'info' },
  CAMPAIGN: { color: '#EC4899', tone: 'danger' },
  COLD_CALL: { color: '#64748B', tone: 'neutral' },
};

function ScoreHeatBar({ score }: { score?: number }) {
  const val = Math.max(0, Math.min(100, Number(score ?? 0)));
  const fill = val >= 60 ? 'bg-[#2F6BFF]' : 'bg-[#171717] dark:bg-[#EDEDED]';
  return (
    <div className="inline-flex items-center gap-2">
      <div className="h-1.5 w-14 overflow-hidden rounded-full bg-[#EFEFEF] dark:bg-[#26262A]">
        <div
          className={cn('cf-viz-seg-grow h-full rounded-full', val > 0 ? fill : 'bg-[#D4D4D8] dark:bg-[#3F3F46]')}
          style={{ width: `${Math.max(val > 0 ? 12 : 6, val)}%` }}
        />
      </div>
      <span className="min-w-[22px] text-right text-xs font-medium tabular-nums text-foreground">
        {val}
      </span>
    </div>
  );
}

export function CrmMarketingLeadPage({
  defaultTab = 'leads',
}: {
  defaultTab?: 'leads' | 'campaigns' | 'rules';
} = {}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab<'leads' | 'campaigns' | 'rules'>(defaultTab, ['leads', 'campaigns', 'rules']);
  const [leadView, setLeadView] = React.useState<'TABLE' | 'FLOW' | 'KANBAN' | 'CARDS'>('TABLE');
  const [leadFlowHandoffs, setLeadFlowHandoffs] = React.useState<CrewHandoff[]>([]);
  const leadFlowSeqRef = React.useRef(0);
  const [showInsights, setShowInsights] = React.useState(false);

  // Leads state
  const [keyword, setKeyword] = React.useState('');
  const [status, setStatus] = React.useState('ALL');
  const [sourceFilter, setSourceFilter] = React.useState<string | null>(null);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  const [leadDialogOpen, setLeadDialogOpen] = React.useState(false);
  const [leadForm, setLeadForm] = React.useState<CrmLeadPayload>({
    leadName: '',
    companyName: '',
    contactName: '',
    phone: '',
    email: '',
    source: 'WEBSITE',
    industry: '',
    remark: '',
  });

  const [convertTarget, setConvertTarget] = React.useState<CrmLeadVO | null>(null);
  const [convertOppName, setConvertOppName] = React.useState('');
  const [convertAmount, setConvertAmount] = React.useState('');

  // Campaign dialog
  const [campaignOpen, setCampaignOpen] = React.useState(false);
  const [campaignForm, setCampaignForm] = React.useState<Partial<CrmCampaignVO>>({
    campaignName: '',
    campaignType: 'ONLINE',
    channel: 'SEARCH',
    status: 'PLANNED',
    budgetAmount: 0,
  });

  // Rule dialog
  const [assignOpen, setAssignOpen] = React.useState(false);
  const [assignForm, setAssignForm] = React.useState<Partial<CrmAssignmentRuleVO>>({
    ruleName: '',
    targetType: 'LEAD',
    assignMode: 'ROUND_ROBIN',
    priority: 10,
    enabledFlag: 1,
    assigneeUserIds: '',
  });

  const [scoreOpen, setScoreOpen] = React.useState(false);
  const [scoreForm, setScoreForm] = React.useState<Partial<CrmLeadScoreRuleVO>>({
    ruleName: '',
    fieldName: 'source',
    operator: 'EQ',
    matchValue: 'REFERRAL',
    scoreDelta: 20,
    enabledFlag: 1,
  });

  const leadsQuery = useQuery({
    queryKey: ['crm', 'leads', keyword, status, pageNum, pageSize],
    queryFn: () =>
      listCrmLeads({
        leadName: keyword || undefined,
        status: status === 'ALL' ? undefined : status,
        pageNum,
        pageSize,
      }),
    enabled: tab === 'leads',
  });

  const campaignsQuery = useQuery({
    queryKey: ['crm', 'campaigns'],
    queryFn: () => listCrmCampaigns({ pageNum: 1, pageSize: 50 }),
    enabled: tab === 'campaigns',
  });

  const assignRulesQuery = useQuery({
    queryKey: ['crm', 'assignment-rules'],
    queryFn: listCrmAssignmentRules,
    enabled: tab === 'rules',
  });

  const scoreRulesQuery = useQuery({
    queryKey: ['crm', 'lead-score-rules'],
    queryFn: listCrmLeadScoreRules,
    enabled: tab === 'rules',
  });

  const createLeadMutation = useMutation({
    mutationFn: createCrmLead,
    onSuccess: () => {
      toast({ message: '线索已创建并自动触发评分与派单引擎', state: 'success' });
      setLeadDialogOpen(false);
      setLeadForm({ leadName: '', companyName: '', contactName: '', phone: '', email: '', source: 'WEBSITE', industry: '', remark: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'leads'] });
    },
  });

  const qualifyMutation = useMutation({
    mutationFn: ({ id, action, version }: { id: number; action: 'QUALIFY' | 'DISQUALIFY'; version?: number }) =>
      qualifyCrmLead(id, { action, version }),
    onSuccess: () => {
      toast({ message: '线索状态已更新', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'leads'] });
    },
  });

  const convertMutation = useMutation({
    mutationFn: ({ id, oppName, amount, version }: { id: number; oppName: string; amount?: number; version?: number }) =>
      convertCrmLead(id, { createOpportunity: true, opportunityName: oppName, expectedAmount: amount, version }),
    onSuccess: () => {
      toast({ message: '线索已转化为客户与商机，历史活动已自动迁移', state: 'success' });
      setConvertTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'leads'] });
    },
  });

  const createCampaignMutation = useMutation({
    mutationFn: createCrmCampaign,
    onSuccess: () => {
      toast({ message: '营销活动已创建', state: 'success' });
      setCampaignOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'campaigns'] });
    },
  });

  const saveAssignMutation = useMutation({
    mutationFn: saveCrmAssignmentRule,
    onSuccess: () => {
      toast({ message: '自动派单规则已保存', state: 'success' });
      setAssignOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'assignment-rules'] });
    },
  });

  const saveScoreMutation = useMutation({
    mutationFn: saveCrmLeadScoreRule,
    onSuccess: () => {
      toast({ message: '线索评分规则已保存', state: 'success' });
      setScoreOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'lead-score-rules'] });
    },
  });

  const rawLeads = leadsQuery.data?.items ?? [];
  const totalLeads = leadsQuery.data?.total ?? rawLeads.length;

  const visibleLeads = React.useMemo(() => {
    if (!sourceFilter) return rawLeads;
    return rawLeads.filter((item) => (item.source || 'OTHER').toUpperCase() === sourceFilter);
  }, [rawLeads, sourceFilter]);

  const leadStats = React.useMemo(() => {
    let fresh = 0;
    let qualified = 0;
    let converted = 0;
    const sourceMap = new Map<string, number>();
    for (const item of rawLeads) {
      if (item.status === 'NEW' || item.status === 'CONTACTED') fresh += 1;
      if (item.status === 'QUALIFIED') qualified += 1;
      if (item.status === 'CONVERTED') converted += 1;
      const src = (item.source || 'OTHER').toUpperCase();
      sourceMap.set(src, (sourceMap.get(src) ?? 0) + 1);
    }
    const segments: BreakdownSegment[] = Array.from(sourceMap.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 6)
      .map(([code, count]) => ({
        id: code,
        label: labelOf(code, CRM_SOURCE_LABELS, '其他渠道'),
        value: count,
        color: SOURCE_STYLE[code]?.color ?? '#64748B',
      }));
    return { fresh, qualified, converted, segments };
  }, [rawLeads]);

  const leadKpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'total-leads',
        label: '线索池总规模',
        value: totalLeads,
        unit: '条',
        tone: 'info',
        hint: `当前页加载 ${rawLeads.length} 条线索`,
        icon: <IconUsers className="size-4" stroke={1.75} />,
        onClick: () => {
          setStatus('ALL');
          setSourceFilter(null);
        },
      },
      {
        id: 'new-leads',
        label: '待跟进 / 审核',
        value: leadStats.fresh,
        unit: '条',
        tone: 'warning',
        hint: '建议优先在右侧决策箱确认',
        icon: <IconFlame className="size-4" stroke={1.75} />,
        onClick: () => setStatus('NEW'),
      },
      {
        id: 'qualified-leads',
        label: '已确认高意向',
        value: leadStats.qualified,
        unit: '条',
        tone: 'success',
        hint: '可一键转化为客户与商机',
        icon: <IconCheck className="size-4" stroke={2} />,
        onClick: () => setStatus('QUALIFIED'),
      },
      {
        id: 'converted-leads',
        label: '已转化商机',
        value: leadStats.converted,
        unit: '条',
        tone: 'default',
        hint: '自动继承线索跟进记录',
        icon: <IconTrendingUp className="size-4" stroke={1.75} />,
        onClick: () => setStatus('CONVERTED'),
      },
    ],
    [totalLeads, rawLeads.length, leadStats],
  );

  const pendingDecisions = React.useMemo<DecisionInboxItem[]>(
    () =>
      rawLeads
        .filter((l) => l.status === 'NEW' || l.status === 'CONTACTED')
        .slice(0, 4)
        .map((l, idx) => ({
          id: String(l.leadId),
          title: l.leadName,
          badge: labelOf(l.source, CRM_SOURCE_LABELS, '渠道线索'),
          detail: `${l.companyName || '未填企业'} · 联系人 ${l.contactName || '—'} · 负责人 ${l.ownerName || '待派单'}`,
          primary: '确认有效',
          secondary: '淘汰线索',
          collapsed: idx > 0,
        })),
    [rawLeads],
  );

  const leadColumns: CrmTableColumn<CrmLeadVO>[] = [
    {
      key: 'leadName',
      title: '线索名称与客户企业',
      width: 280,
      minWidth: 220,
      render: (row) => (
        <div className="flex min-w-0 items-center gap-2.5">
          <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] bg-[#F4F4F4] text-[12px] font-medium text-[#404040] dark:bg-[#26262A] dark:text-[#D4D4D8]">
            {(row.companyName || row.leadName || '线').slice(0, 1)}
          </span>
          <div className="min-w-0">
            <div className="truncate font-medium text-foreground">
              {row.leadName}
            </div>
            <div className="truncate text-[11.5px] text-muted-foreground">
              {row.companyName || '未填企业'} · <span className="font-mono">{row.leadNo || `#${row.leadId}`}</span>
            </div>
          </div>
        </div>
      ),
    },
    {
      key: 'contact',
      title: '联系人与电话',
      width: 195,
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">{row.contactName || '—'}</div>
          <div className="mt-0.5 flex items-center gap-1 text-[11px] text-muted-foreground tabular-nums">
            <IconPhone className="size-3 shrink-0 text-slate-400" stroke={1.75} />
            <SensitiveRevealText
              masked={row.phone || row.mobile || row.email}
              canReveal={Boolean(row.canViewPlaintext)}
              onReveal={async () => {
                const plain = await revealCrmLeadSensitive(row.leadId, 'VIEW');
                return plain.phone || plain.mobile || plain.email || '—';
              }}
            />
          </div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 102,
      render: (row) => {
        const meta = leadStatusMeta[row.status] || {
          label: labelOf(row.status, COMMON_STATUS_LABELS),
          tone: 'neutral' as BadgeTone,
        };
        return <Badge tone={meta.tone} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'score',
      title: '意向评分',
      width: 120,
      render: (row) => <ScoreHeatBar score={row.score} />,
    },
    {
      key: 'source',
      title: '来源与行业',
      width: 155,
      render: (row) => {
        const srcKey = (row.source || 'OTHER').toUpperCase();
        const tone = SOURCE_STYLE[srcKey]?.tone ?? 'neutral';
        return (
          <div className="flex flex-col items-start gap-0.5">
            <Badge tone={tone}>{labelOf(row.source, CRM_SOURCE_LABELS)}</Badge>
            <span className="text-[11px] text-muted-foreground">{row.industry || '通用行业'}</span>
          </div>
        );
      },
    },
    {
      key: 'owner',
      title: '负责人',
      width: 126,
      render: (row) =>
        row.ownerName ? (
          <div className="flex items-center gap-1.5">
            <Avatar size="xs">
              <AvatarFallback seed={row.ownerName}>{row.ownerName.slice(0, 1)}</AvatarFallback>
            </Avatar>
            <span className="truncate text-xs font-medium text-foreground">{row.ownerName}</span>
          </div>
        ) : (
          <Badge tone="warning" dot>待派单</Badge>
        ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 185,
      pinned: 'right',
      align: 'right',
      resizable: false,
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          {row.status !== 'QUALIFIED' && row.status !== 'CONVERTED' && (
            <Button
              size="xs"
              variant="outline"
              onClick={() => qualifyMutation.mutate({ id: row.leadId, action: 'QUALIFY', version: row.version })}
            >
              <IconCheck className="size-3 text-emerald-600" stroke={2.2} />
              <span>确认</span>
            </Button>
          )}
          {row.status !== 'CONVERTED' && row.status !== 'DISQUALIFIED' && (
            <Button
              size="icon-xs"
              variant="ghost"
              title="淘汰线索"
              onClick={() => qualifyMutation.mutate({ id: row.leadId, action: 'DISQUALIFY', version: row.version })}
            >
              <IconX className="size-3.5 text-slate-400 hover:text-rose-500" />
            </Button>
          )}
          {row.status === 'QUALIFIED' && (
            <Button
              size="xs"
              onClick={() => {
                setConvertTarget(row);
                setConvertOppName(`${row.companyName || row.leadName} 合作商机`);
                setConvertAmount(String(row.estimatedAmount || ''));
              }}
            >
              <IconTransform className="size-3" />
              <span>转客户</span>
            </Button>
          )}
        </div>
      ),
    },
  ];

  const campaignColumns: CrmTableColumn<CrmCampaignVO>[] = [
    { key: 'name', title: '活动名称', width: 240, render: (r) => <span className="font-semibold">{r.campaignName}</span> },
    {
      key: 'type',
      title: '类型 / 渠道',
      width: 180,
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Badge tone="info">{labelOf(r.campaignType, CRM_CAMPAIGN_TYPE_LABELS)}</Badge>
          <span className="text-xs text-muted-foreground">{labelOf(r.channel, CRM_CHANNEL_LABELS)}</span>
        </div>
      ),
    },
    { key: 'status', title: '状态', width: 110, render: (r) => <Badge tone="success" dot>{labelOf(r.status, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'budget', title: '预算金额', width: 140, align: 'right', render: (r) => <span className="font-semibold tabular-nums">¥{Number(r.budgetAmount || 0).toLocaleString()}</span> },
    { key: 'dates', title: '起止日期', width: 200, render: (r) => <span className="text-xs text-muted-foreground tabular-nums">{r.startDate || '—'} ~ {r.endDate || '—'}</span> },
  ];

  const kanbanLanes = React.useMemo(() => {
    const keys = ['NEW', 'CONTACTED', 'QUALIFIED', 'CONVERTED'] as const;
    return keys.map((k) => ({
      key: k,
      meta: leadStatusMeta[k],
      items: visibleLeads.filter((l) => l.status === k),
    }));
  }, [visibleLeads]);

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="线索与营销获客"
        subtitle="统一线索单一状态流转，自动评分与轮询/负载派单联动"
        badge={<Badge tone="success">共 {totalLeads} 条线索</Badge>}
        extraLeft={
          <SegmentedControl<'leads' | 'campaigns' | 'rules'>
            size="sm"
            value={tab}
            onChange={setTab}
            options={[
              { value: 'leads', label: '线索管理', count: totalLeads },
              { value: 'campaigns', label: '营销活动', count: campaignsQuery.data?.items?.length },
              { value: 'rules', label: '派单与评分规则' },
            ]}
          />
        }
        actions={
          <div className="flex items-center gap-2">
            {tab === 'leads' && (
              <>
                <Button size="default" variant="outline" onClick={() => void leadsQuery.refetch()}>
                  <IconRefresh className={leadsQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'} stroke={1.75} />
                  <span>刷新</span>
                </Button>
                <Button size="default" onClick={() => setLeadDialogOpen(true)}>
                  <IconPlus className="size-3.5" stroke={2} />
                  <span>新建线索</span>
                </Button>
              </>
            )}
            {tab === 'campaigns' && (
              <Button size="default" onClick={() => setCampaignOpen(true)}>
                <IconPlus className="size-3.5" stroke={2} />
                <span>新建活动</span>
              </Button>
            )}
            {tab === 'rules' && (
              <>
                <Button size="default" variant="outline" onClick={() => setScoreOpen(true)}>
                  <IconSparkles className="size-3.5" stroke={1.75} />
                  <span>新增评分规则</span>
                </Button>
                <Button size="default" onClick={() => setAssignOpen(true)}>
                  <IconPlus className="size-3.5" stroke={2} />
                  <span>新增派单规则</span>
                </Button>
              </>
            )}
          </div>
        }
        filterBar={
          tab === 'leads' ? (
            <>
              <div className="flex flex-wrap items-center gap-2">
                <div className="relative w-60">
                  <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400" stroke={1.75} />
                  <Input
                    className="pl-8"
                    placeholder="搜索线索或企业名称…"
                    value={keyword}
                    onChange={(e) => {
                      setKeyword(e.target.value);
                      setPageNum(1);
                    }}
                  />
                </div>
                <Select value={status} onValueChange={(v) => { if (v) { setStatus(v); setPageNum(1); } }}>
                  <SelectTrigger className="w-[136px]">
                    <SelectValue placeholder="全部状态" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部状态</SelectItem>
                    {Object.entries(leadStatusMeta).map(([k, v]) => (
                      <SelectItem key={k} value={k}>{v.label}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {sourceFilter ? (
                  <Button
                    size="xs"
                    variant="outline"
                    onClick={() => setSourceFilter(null)}
                    className="rounded-full"
                  >
                    <span>渠道：{labelOf(sourceFilter, CRM_SOURCE_LABELS)}</span>
                    <IconX className="size-3" />
                  </Button>
                ) : null}
              </div>

              <div className="flex items-center gap-2">
                <Button
                  size="sm"
                  variant={showInsights ? 'secondary' : 'outline'}
                  onClick={() => setShowInsights((v) => !v)}
                >
                  <IconSparkles className="size-3.5" stroke={1.75} />
                  <span>{showInsights ? '收起快审与分析' : `快审与渠道分布 (${pendingDecisions.length})`}</span>
                </Button>
                <SegmentedControl<'TABLE' | 'FLOW' | 'KANBAN' | 'CARDS'>
                  size="sm"
                  value={leadView}
                  onChange={setLeadView}
                  options={[
                    { value: 'TABLE', label: '表格', icon: <IconList className="size-3.5" stroke={1.8} /> },
                    { value: 'FLOW', label: '流光管线', icon: <IconGitBranch className="size-3.5" stroke={1.8} /> },
                    { value: 'KANBAN', label: '看板', icon: <IconLayoutColumns className="size-3.5" stroke={1.8} /> },
                    { value: 'CARDS', label: '画廊', icon: <IconLayoutGrid className="size-3.5" stroke={1.8} /> },
                  ]}
                />
              </div>
            </>
          ) : undefined
        }
      />

      <div className="min-h-0 min-w-0 flex-1 space-y-4 overflow-y-auto p-5">
        {tab === 'leads' ? (
          <>
            {/* 1:1 affectui 极简指标条（零多余底盒与渐变装饰） */}
            <KpiBoard items={leadKpis} />

            {/* 可展开的 affectui 渠道分布条与交互式线索快审决策箱 */}
            {showInsights ? (
              <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
                <CompactBreakdown
                  className="lg:col-span-7"
                  title="线索渠道来源分布"
                  subtitle="点击任一渠道联动筛选下方列表"
                  unit="条"
                  segments={leadStats.segments}
                  activeId={sourceFilter}
                  onSelect={(id) => setSourceFilter((prev) => (prev === id ? null : id))}
                />
                <div className="lg:col-span-5">
                  <DecisionInbox
                    title="线索快审决策箱"
                    emptyText="当前页新线索均已审核完毕"
                    decisions={pendingDecisions}
                    onDecide={(item, answer) => {
                      const hit = rawLeads.find((l) => String(l.leadId) === item.id);
                      if (!hit) return;
                      qualifyMutation.mutate({
                        id: hit.leadId,
                        action: answer === 'primary' ? 'QUALIFY' : 'DISQUALIFY',
                        version: hit.version,
                      });
                    }}
                  />
                </div>
              </div>
            ) : null}

            {leadView === 'TABLE' ? (
              <CrmTable
                trayTitle={`线索清单（${visibleLeads.length} / ${totalLeads}）`}
                columns={leadColumns}
                data={visibleLeads}
                rowKey={(r) => r.leadId}
                loading={leadsQuery.isLoading}
                footer={
                  <Pagination
                    pageNum={pageNum}
                    pageSize={pageSize}
                    total={leadsQuery.data?.total ?? 0}
                    onPageChange={setPageNum}
                    onPageSizeChange={(s) => {
                      setPageSize(s);
                      setPageNum(1);
                    }}
                    className="border-t-0 px-2.5 pt-2 pb-1"
                  />
                }
              />
            ) : leadView === 'FLOW' ? (
              <div className="rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
                <div className="rounded-[14px] border border-[#E5E5E5] bg-card px-5 py-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                  <AgentCrew
                    title={`线索分级流转管线（当前页 ${visibleLeads.length} 条 · 点击节点可直接确认或转商机）`}
                    unitLabel="线索节点"
                    handoffs={leadFlowHandoffs}
                    root={{
                      id: 'lead-flow-root',
                      name: '线索获客分配池',
                      subtitle: `总计 ${totalLeads} 条`,
                      status: 'active',
                      activity: `新建待审 ${kanbanLanes[0]?.items.length ?? 0} · 已确认 ${kanbanLanes[2]?.items.length ?? 0}`,
                      progress: visibleLeads.length ? (kanbanLanes[2]?.items.length ?? 0) / visibleLeads.length : 0.4,
                      progressLabel: `${visibleLeads.length} 条在途`,
                      children: kanbanLanes.slice(0, 3).map((lane) => ({
                        id: `lead-lane-${lane.key}`,
                        name: lane.meta.label,
                        subtitle: `${lane.items.length} 条线索`,
                        status: lane.key === 'NEW' ? 'waiting' : lane.key === 'QUALIFIED' ? 'done' : 'active',
                        activity: lane.items[0] ? `最新：${lane.items[0].leadName}` : `暂无${lane.meta.label}线索`,
                        progress: visibleLeads.length ? lane.items.length / visibleLeads.length : 0,
                        progressLabel: `${lane.items.length} 条`,
                        children: lane.items.slice(0, 2).map((row) => ({
                          id: `lead-item-${row.leadId}`,
                          name: row.leadName,
                          subtitle: row.companyName || '待补企业',
                          status:
                            row.status === 'QUALIFIED' || row.status === 'CONVERTED'
                              ? 'done'
                              : row.status === 'NEW'
                                ? 'waiting'
                                : 'active',
                          activity: `${labelOf(row.source, CRM_SOURCE_LABELS)} · 评分 ${row.score ?? 0}`,
                          progress: Math.min(1, Math.max(0.08, Number(row.score ?? 0) / 100)),
                          progressLabel: `${row.score ?? 0} 分`,
                          task: `联系人：${row.contactName || '-'} · 电话：${row.phone || '-'} · 负责人：${row.ownerName || '待派单'}`,
                          inspectLabel: row.status === 'QUALIFIED' ? '转客户与商机' : '确认有效线索',
                          payload: row,
                        })),
                      })),
                    } satisfies CrewNode}
                    onSteer={(node, action, msg) => {
                      const row = node.payload as CrmLeadVO | undefined;
                      if (action === 'message' && msg) {
                        const seq = ++leadFlowSeqRef.current;
                        setLeadFlowHandoffs((prev) => [
                          ...prev.slice(-6),
                          { id: `lf-${seq}`, from: 'lead-flow-root', to: node.id, label: msg },
                        ]);
                        toast({ message: `已记录线索跟进批注：${msg}`, state: 'success' });
                        return;
                      }
                      if (!row) return;
                      if (action === 'approve' || (action === 'inspect' && row.status !== 'QUALIFIED')) {
                        const seq = ++leadFlowSeqRef.current;
                        setLeadFlowHandoffs((prev) => [
                          ...prev.slice(-6),
                          { id: `lf-${seq}`, from: node.id, to: 'lead-lane-QUALIFIED', label: '确认有效' },
                        ]);
                        qualifyMutation.mutate({ id: row.leadId, action: 'QUALIFY', version: row.version });
                      } else if (action === 'decline') {
                        qualifyMutation.mutate({ id: row.leadId, action: 'DISQUALIFY', version: row.version });
                      } else if (action === 'inspect' && row.status === 'QUALIFIED') {
                        setConvertTarget(row);
                        setConvertOppName(`${row.companyName || row.leadName} 合作商机`);
                        setConvertAmount(String(row.estimatedAmount || ''));
                      }
                    }}
                  />
                </div>
              </div>
            ) : leadView === 'KANBAN' ? (
              <div className="grid grid-cols-1 gap-3 md:grid-cols-2 xl:grid-cols-4">
                {kanbanLanes.map((lane) => (
                  <div
                    key={lane.key}
                    className="flex flex-col rounded-[16px] bg-[#F4F4F4] p-2 dark:bg-[#161618]"
                  >
                    <div className="flex items-center justify-between px-2.5 pb-2 pt-1">
                      <span className="text-[12.5px] font-medium text-foreground">{lane.meta.label}</span>
                      <Badge tone={lane.meta.tone}>{lane.items.length}</Badge>
                    </div>
                    <div className="space-y-2">
                      {lane.items.length === 0 ? (
                        <div className="rounded-[12px] border border-dashed border-[#DFDFDF] py-8 text-center text-xs text-muted-foreground dark:border-[#2A2A2E]">
                          暂无{lane.meta.label}线索
                        </div>
                      ) : (
                        lane.items.map((row) => {
                          const srcTone = SOURCE_STYLE[(row.source || 'OTHER').toUpperCase()]?.tone ?? 'neutral';
                          return (
                            <div
                              key={row.leadId}
                              className="rounded-[12px] border border-[#E5E5E5] bg-card p-3 shadow-[0_1px_2px_rgba(0,0,0,0.04)] transition-colors hover:border-[#D4D4D4] dark:border-[#2A2A2E]"
                            >
                              <div className="flex items-start justify-between gap-2">
                                <div className="min-w-0">
                                  <div className="truncate text-[13px] font-medium text-foreground">{row.leadName}</div>
                                  <div className="mt-0.5 truncate text-[11.5px] text-muted-foreground">{row.companyName || '未填企业'}</div>
                                </div>
                                <Badge tone={srcTone}>{labelOf(row.source, CRM_SOURCE_LABELS)}</Badge>
                              </div>
                              <div className="mt-2.5 flex items-center justify-between">
                                <ScoreHeatBar score={row.score} />
                                {row.ownerName ? (
                                  <div className="flex items-center gap-1.5 text-[11.5px] text-muted-foreground">
                                    <Avatar size="xs">
                                      <AvatarFallback seed={row.ownerName}>{row.ownerName.slice(0, 1)}</AvatarFallback>
                                    </Avatar>
                                    <span>{row.ownerName}</span>
                                  </div>
                                ) : null}
                              </div>
                              <div className="mt-2.5 flex items-center justify-end gap-1 border-t border-border pt-2">
                                {row.status !== 'QUALIFIED' && row.status !== 'CONVERTED' ? (
                                  <Button
                                    size="xs"
                                    variant="outline"
                                    onClick={() => qualifyMutation.mutate({ id: row.leadId, action: 'QUALIFY', version: row.version })}
                                  >
                                    <IconCheck className="size-3" />
                                    <span>确认</span>
                                  </Button>
                                ) : null}
                                {row.status === 'QUALIFIED' ? (
                                  <Button
                                    size="xs"
                                    onClick={() => {
                                      setConvertTarget(row);
                                      setConvertOppName(`${row.companyName || row.leadName} 合作商机`);
                                      setConvertAmount(String(row.estimatedAmount || ''));
                                    }}
                                  >
                                    <IconTransform className="size-3" />
                                    <span>转客户</span>
                                  </Button>
                                ) : null}
                              </div>
                            </div>
                          );
                        })
                      )}
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <div className="space-y-3">
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                  {visibleLeads.map((row) => {
                    const meta = leadStatusMeta[row.status] || { label: labelOf(row.status, COMMON_STATUS_LABELS), tone: 'neutral' as BadgeTone };
                    const srcTone = SOURCE_STYLE[(row.source || 'OTHER').toUpperCase()]?.tone ?? 'neutral';
                    return (
                      <div
                        key={row.leadId}
                        className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]"
                      >
                        <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                          <div className="flex items-start justify-between gap-2">
                            <span className="flex size-8 shrink-0 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-xs font-semibold text-[#404040] dark:bg-[#26262A] dark:text-[#D4D4D8]">
                              {(row.companyName || row.leadName || '线').slice(0, 1)}
                            </span>
                            <Badge tone={meta.tone} dot>{meta.label}</Badge>
                          </div>
                          <div className="mt-2.5 min-w-0">
                            <div className="truncate text-[13.5px] font-medium text-foreground">{row.leadName}</div>
                            <div className="mt-0.5 truncate text-[11.5px] text-muted-foreground">{row.companyName || '未填企业'} · {row.industry || '通用行业'}</div>
                          </div>
                          <div className="mt-3 flex items-center justify-between gap-2">
                            <Badge tone={srcTone}>{labelOf(row.source, CRM_SOURCE_LABELS)}</Badge>
                            <ScoreHeatBar score={row.score} />
                          </div>
                          <div className="mt-3 flex items-center justify-between border-t border-border pt-2.5 text-xs">
                            <span className="truncate text-muted-foreground">{row.contactName || '—'} · {row.ownerName || '待派单'}</span>
                            {row.status !== 'QUALIFIED' && row.status !== 'CONVERTED' ? (
                              <Button
                                size="xs"
                                variant="outline"
                                onClick={() => qualifyMutation.mutate({ id: row.leadId, action: 'QUALIFY', version: row.version })}
                              >
                                确认
                              </Button>
                            ) : row.status === 'QUALIFIED' ? (
                              <Button
                                size="xs"
                                onClick={() => {
                                  setConvertTarget(row);
                                  setConvertOppName(`${row.companyName || row.leadName} 合作商机`);
                                  setConvertAmount(String(row.estimatedAmount || ''));
                                }}
                              >
                                转客户
                              </Button>
                            ) : null}
                          </div>
                        </div>
                      </div>
                    );
                  })}
                </div>
                <div className="rounded-[14px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
                  <Pagination
                    pageNum={pageNum}
                    pageSize={pageSize}
                    total={leadsQuery.data?.total ?? 0}
                    onPageChange={setPageNum}
                    onPageSizeChange={(s) => {
                      setPageSize(s);
                      setPageNum(1);
                    }}
                    className="border-t-0"
                  />
                </div>
              </div>
            )}
          </>
        ) : null}

        {tab === 'campaigns' ? (
          <div className="space-y-3">
            {(campaignsQuery.data?.items ?? []).length > 0 ? (
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {(campaignsQuery.data?.items ?? []).map((c) => (
                  <div
                    key={c.campaignId}
                    className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]"
                  >
                    <div className="rounded-[14px] border border-[#E5E5E5] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
                      <div className="flex items-start justify-between gap-2">
                        <span className="flex size-8 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-[#525252] dark:bg-[#26262A] dark:text-[#D4D4D8]">
                          <IconSpeakerphone className="size-4" stroke={1.75} />
                        </span>
                        <Badge tone="success" dot>{labelOf(c.status, COMMON_STATUS_LABELS)}</Badge>
                      </div>
                      <div className="mt-3 text-[14px] font-medium text-foreground">{c.campaignName}</div>
                      <div className="mt-1 flex items-center gap-1.5 text-xs text-muted-foreground">
                        <Badge tone="neutral">{labelOf(c.campaignType, CRM_CAMPAIGN_TYPE_LABELS)}</Badge>
                        <span>{labelOf(c.channel, CRM_CHANNEL_LABELS)}</span>
                      </div>
                      <div className="mt-3 flex items-baseline justify-between border-t border-border pt-2.5 text-xs">
                        <span className="text-muted-foreground tabular-nums">{c.startDate || '长期'} ~ {c.endDate || '长期'}</span>
                        <span className="text-sm font-semibold text-foreground tabular-nums">¥{Number(c.budgetAmount || 0).toLocaleString()}</span>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            ) : null}
            <CrmTable
              columns={campaignColumns}
              data={campaignsQuery.data?.items ?? []}
              rowKey={(r) => r.campaignId}
              loading={campaignsQuery.isLoading}
            />
          </div>
        ) : null}

        {tab === 'rules' ? (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            {/* 自动派单规则引擎卡片组 */}
            <div className="space-y-2.5 rounded-[14px] border border-[#E7E7EA] bg-card p-4 shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#27272B]">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="flex size-7 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-[#525252] dark:bg-[#26262A] dark:text-[#D4D4D8]">
                    <IconBolt className="size-4" stroke={1.75} />
                  </span>
                  <h3 className="text-sm font-medium text-foreground">线索自动派单规则</h3>
                </div>
                <Badge tone="neutral">{(assignRulesQuery.data ?? []).length} 条生效</Badge>
              </div>
              {(assignRulesQuery.data ?? []).length === 0 ? (
                <Empty>
                  <EmptyIcon><IconBolt className="size-5" /></EmptyIcon>
                  <EmptyTitle>暂未配置派单规则</EmptyTitle>
                  <EmptyDescription>点击右上角新增轮询或最低负载自动派单策略。</EmptyDescription>
                </Empty>
              ) : (
                <div className="space-y-2">
                  {(assignRulesQuery.data ?? []).map((r) => (
                    <div
                      key={r.ruleId}
                      className="flex items-center justify-between gap-3 rounded-[10px] border border-border/75 bg-slate-50/60 px-3.5 py-2.5 transition-colors hover:border-primary/35 dark:bg-slate-900/50"
                    >
                      <div className="min-w-0">
                        <div className="flex items-center gap-2">
                          <span className="truncate text-[13px] font-semibold text-foreground">{r.ruleName}</span>
                          <Badge tone="info">{labelOf(r.assignMode, CRM_ASSIGN_MODE_LABELS)}</Badge>
                        </div>
                        <div className="mt-1 text-xs text-muted-foreground">
                          来源：{labelOf(r.matchSource, CRM_SOURCE_LABELS, '任意')} · 行业：{r.matchIndustry || '任意'} · 成员：{r.assigneeUserIds || '自动池'}
                        </div>
                      </div>
                      <Badge tone="neutral">优先级 {r.priority}</Badge>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {/* 线索评分规则引擎卡片组 */}
            <div className="space-y-2.5 rounded-[14px] border border-border/85 bg-card p-4 shadow-xs">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2">
                  <span className="flex size-7 items-center justify-center rounded-[8px] bg-emerald-50 text-emerald-600 ring-1 ring-inset ring-emerald-200/70">
                    <IconSparkles className="size-4" stroke={1.8} />
                  </span>
                  <h3 className="text-sm font-semibold text-foreground">线索自动评分规则</h3>
                </div>
                <Badge tone="success">{(scoreRulesQuery.data ?? []).length} 条规则</Badge>
              </div>
              {(scoreRulesQuery.data ?? []).length === 0 ? (
                <Empty>
                  <EmptyIcon><IconSparkles className="size-5" /></EmptyIcon>
                  <EmptyTitle>暂未配置评分规则</EmptyTitle>
                  <EmptyDescription>配置来源、行业或预计金额加分项，自动高亮高意向线索。</EmptyDescription>
                </Empty>
              ) : (
                <div className="space-y-2">
                  {(scoreRulesQuery.data ?? []).map((r) => (
                    <div
                      key={r.ruleId}
                      className="flex items-center justify-between gap-3 rounded-[10px] border border-border/75 bg-slate-50/60 px-3.5 py-2.5 transition-colors hover:border-emerald-500/35 dark:bg-slate-900/50"
                    >
                      <div className="min-w-0">
                        <div className="truncate text-[13px] font-semibold text-foreground">{r.ruleName}</div>
                        <div className="mt-1 flex flex-wrap items-center gap-1 text-xs text-muted-foreground">
                          <Badge tone="neutral">{labelOf(r.fieldName, CRM_SCORE_FIELD_LABELS)}</Badge>
                          <span>{labelOf(r.operator, CRM_SCORE_OPERATOR_LABELS)}</span>
                          <Badge tone="info">{labelOf(r.matchValue, CRM_SOURCE_LABELS, '任意')}</Badge>
                        </div>
                      </div>
                      <Badge tone={r.scoreDelta >= 0 ? 'success' : 'danger'} size="md">
                        {r.scoreDelta >= 0 ? `+${r.scoreDelta} 分` : `${r.scoreDelta} 分`}
                      </Badge>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        ) : null}
      </div>

      {/* 新建线索 */}
      <Dialog open={leadDialogOpen} onOpenChange={setLeadDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>新建销售线索</DialogTitle>
            <DialogDescription>未指定负责人时将自动匹配派单引擎规则进行轮询或按负载分配。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div className="space-y-1 sm:col-span-2">
              <label className="text-xs text-muted-foreground">线索名称 *</label>
              <Input value={leadForm.leadName} onChange={(e) => setLeadForm((p) => ({ ...p, leadName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">客户公司</label>
              <Input value={leadForm.companyName || ''} onChange={(e) => setLeadForm((p) => ({ ...p, companyName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">联系人</label>
              <Input value={leadForm.contactName || ''} onChange={(e) => setLeadForm((p) => ({ ...p, contactName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">联系电话</label>
              <Input value={leadForm.phone || ''} onChange={(e) => setLeadForm((p) => ({ ...p, phone: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">来源渠道</label>
              <Select value={leadForm.source || 'WEBSITE'} onValueChange={(v) => { if (v) setLeadForm((p) => ({ ...p, source: v })); }}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="WEBSITE">官网咨询</SelectItem>
                  <SelectItem value="REFERRAL">客户转介绍</SelectItem>
                  <SelectItem value="EVENT">行业展会</SelectItem>
                  <SelectItem value="CHANNEL">渠道合作</SelectItem>
                  <SelectItem value="ADS">线上广告</SelectItem>
                  <SelectItem value="CAMPAIGN">市场活动</SelectItem>
                  <SelectItem value="COLD_CALL">主动开拓</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1 sm:col-span-2">
              <label className="text-xs text-muted-foreground">备注</label>
              <Textarea rows={2} value={leadForm.remark || ''} onChange={(e) => setLeadForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setLeadDialogOpen(false)}>取消</Button>
            <Button disabled={!leadForm.leadName.trim() || createLeadMutation.isPending} onClick={() => createLeadMutation.mutate(leadForm)}>
              创建线索
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 线索转客户+商机 */}
      <Dialog open={Boolean(convertTarget)} onOpenChange={(open) => !open && setConvertTarget(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>线索转化为客户与商机</DialogTitle>
            <DialogDescription>将自动创建客户档案、联系人、动态首阶段商机，并迁移线索历史跟进活动。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">商机名称</label>
              <Input value={convertOppName} onChange={(e) => setConvertOppName(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">预计商机金额（元）</label>
              <Input type="number" value={convertAmount} onChange={(e) => setConvertAmount(e.target.value)} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setConvertTarget(null)}>取消</Button>
            <Button
              disabled={convertMutation.isPending}
              onClick={() =>
                convertTarget &&
                convertMutation.mutate({
                  id: convertTarget.leadId,
                  oppName: convertOppName.trim() || convertTarget.leadName,
                  amount: convertAmount ? Number(convertAmount) : undefined,
                  version: convertTarget.version,
                })
              }
            >
              确认转化
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建营销活动 */}
      <Dialog open={campaignOpen} onOpenChange={setCampaignOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新建营销活动</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="活动名称" value={campaignForm.campaignName || ''} onChange={(e) => setCampaignForm((p) => ({ ...p, campaignName: e.target.value }))} />
            <Input type="number" placeholder="预算金额" value={String(campaignForm.budgetAmount ?? 0)} onChange={(e) => setCampaignForm((p) => ({ ...p, budgetAmount: Number(e.target.value) }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCampaignOpen(false)}>取消</Button>
            <Button disabled={!campaignForm.campaignName?.trim()} onClick={() => createCampaignMutation.mutate(campaignForm)}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增派单规则 */}
      <Dialog open={assignOpen} onOpenChange={setAssignOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新增自动派单规则</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="规则名称" value={assignForm.ruleName || ''} onChange={(e) => setAssignForm((p) => ({ ...p, ruleName: e.target.value }))} />
            <Select value={assignForm.assignMode || 'ROUND_ROBIN'} onValueChange={(v) => { if (v) setAssignForm((p) => ({ ...p, assignMode: v })); }}>
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ROUND_ROBIN">顺序轮询分配</SelectItem>
                <SelectItem value="LEAST_LOAD">最低负载优先</SelectItem>
              </SelectContent>
            </Select>
            <Select
              value={assignForm.matchSource || '__ALL__'}
              onValueChange={(v) => setAssignForm((p) => ({ ...p, matchSource: v && v !== '__ALL__' ? v : '' }))}
            >
              <SelectTrigger><SelectValue placeholder="匹配来源（默认全部来源）" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="__ALL__">不限来源（匹配全部）</SelectItem>
                <SelectItem value="WEBSITE">官网咨询</SelectItem>
                <SelectItem value="REFERRAL">客户转介绍</SelectItem>
                <SelectItem value="EVENT">行业展会</SelectItem>
                <SelectItem value="CHANNEL">渠道合作</SelectItem>
                <SelectItem value="ADS">线上广告</SelectItem>
              </SelectContent>
            </Select>
            <UnifiedOrgPicker
              mode="user"
              multiple
              placeholder="搜索并选择接单成员…"
              value={(assignForm.assigneeUserIds || '')
                .replace(/[\[\]]/g, '')
                .split(/[,，\s]+/)
                .map((s) => Number(s.trim()))
                .filter((n) => Number.isFinite(n) && n > 0)}
              onChange={(val) => {
                const ids = Array.isArray(val) ? val : val ? [val] : [];
                setAssignForm((p) => ({ ...p, assigneeUserIds: ids.join(',') }));
              }}
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setAssignOpen(false)}>取消</Button>
            <Button disabled={!assignForm.ruleName?.trim()} onClick={() => saveAssignMutation.mutate(assignForm)}>保存规则</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增评分规则 */}
      <Dialog open={scoreOpen} onOpenChange={setScoreOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新增线索评分规则</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="规则名称" value={scoreForm.ruleName || ''} onChange={(e) => setScoreForm((p) => ({ ...p, ruleName: e.target.value }))} />
            <Select value={scoreForm.fieldName || 'source'} onValueChange={(v) => { if (v) setScoreForm((p) => ({ ...p, fieldName: v })); }}>
              <SelectTrigger><SelectValue placeholder="选择评分维度" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="source">线索来源</SelectItem>
                <SelectItem value="industry">所属行业</SelectItem>
                <SelectItem value="estimatedAmount">预计金额</SelectItem>
                <SelectItem value="companyName">企业名称</SelectItem>
              </SelectContent>
            </Select>
            <Select value={scoreForm.operator || 'EQ'} onValueChange={(v) => { if (v) setScoreForm((p) => ({ ...p, operator: v })); }}>
              <SelectTrigger><SelectValue placeholder="选择判断条件" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="EQ">等于</SelectItem>
                <SelectItem value="CONTAINS">包含</SelectItem>
                <SelectItem value="GTE">不小于</SelectItem>
                <SelectItem value="NOT_EMPTY">已填写</SelectItem>
              </SelectContent>
            </Select>
            <Input placeholder="匹配内容（如：客户转介绍 / 软件服务 / 100000）" value={scoreForm.matchValue || ''} onChange={(e) => setScoreForm((p) => ({ ...p, matchValue: e.target.value }))} />
            <Input type="number" placeholder="加减分值" value={String(scoreForm.scoreDelta ?? 10)} onChange={(e) => setScoreForm((p) => ({ ...p, scoreDelta: Number(e.target.value) }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setScoreOpen(false)}>取消</Button>
            <Button disabled={!scoreForm.ruleName?.trim()} onClick={() => saveScoreMutation.mutate(scoreForm)}>保存规则</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

export default CrmMarketingLeadPage;
