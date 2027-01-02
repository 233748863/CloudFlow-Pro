import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCheck,
  IconCoin,
  IconFileDescription,
  IconFileInvoice,
  IconFlame,
  IconPlus,
  IconRefresh,
  IconSend,
  IconTrendingUp,
  IconTrophy,
} from '@tabler/icons-react';
import {
  advanceCrmOpportunityStage,
  createCrmOpportunity,
  getCrmOpportunityBoard,
  listCrmOpportunities,
  listCrmSalesStages,
  winCrmOpportunity,
  type CrmOpportunityBoardCard,
  type CrmOpportunityVO,
  type CrmSalesStageVO,
} from '@/services/crm/opportunities';
import {
  acceptCrmQuote,
  createContractFromQuote,
  createCrmQuoteFromOpportunity,
  listCrmQuotes,
  sendCrmQuote,
  submitCrmQuoteApproval,
  type CrmQuoteVO,
} from '@/services/crm/quotes';
import { listCrmPriceBooks } from '@/services/crm/products';
import {
  COMMON_STATUS_LABELS,
  CRM_STAGE_LABELS,
  CURRENCY_LABELS,
  labelOf,
} from '@/lib/enum-labels';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { ApprovalStatusBadge } from '@/components/patterns/workflow';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import { CrmOpportunityDetailSheet } from './_components/CrmOpportunityDetailSheet';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { CompactBreakdown, type BreakdownSegment } from '@/components/ui/compact-breakdown';
import { ProgressTracker } from '@/components/ui/progress-tracker';
import { AgentCrew, type CrewHandoff, type CrewNode } from '@/components/ui/agent-crew';
import { TaskBoard, type TaskBoardCard, type TaskBoardStatus } from '@/components/ui/task-board';
import { Avatar, AvatarFallback } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge, type BadgeTone } from '@/components/ui/badge';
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
import { useBreakpoint } from '@/hooks/useBreakpoint';

const quoteStatusMeta: Record<string, { label: string; tone: BadgeTone }> = {
  DRAFT: { label: '草稿', tone: 'neutral' },
  PENDING: { label: '审批中', tone: 'warning' },
  APPROVED: { label: '已审批', tone: 'info' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  SENT: { label: '已发送客户', tone: 'purple' },
  ACCEPTED: { label: '客户已接受', tone: 'success' },
  EXPIRED: { label: '已过期', tone: 'neutral' },
};

function fmtMoney(v?: number | null): string {
  const n = Number(v ?? 0);
  return `¥${n.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`;
}

export function CrmOpportunityQuotePage({
  defaultTab = 'board',
}: {
  defaultTab?: 'board' | 'flow' | 'list' | 'quotes' | 'stages';
} = {}) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab<'board' | 'flow' | 'list' | 'quotes' | 'stages'>(defaultTab, ['board', 'flow', 'list', 'quotes', 'stages']);
  const [detailOpp, setDetailOpp] = React.useState<{ opportunityId: number; opportunityName: string; version?: number } | null>(null);
  const [oppFlowHandoffs, setOppFlowHandoffs] = React.useState<CrewHandoff[]>([]);
  const oppFlowSeqRef = React.useRef(0);
  const isMobile = useBreakpoint() === 'mobile';
  const [mobileStage, setMobileStage] = React.useState<string>('');
  const [oppPage, setOppPage] = React.useState(1);
  const [quotePage, setQuotePage] = React.useState(1);
  const [quoteStatus, setQuoteStatus] = React.useState('ALL');

  const [createOppOpen, setCreateOppOpen] = React.useState(false);
  const [oppForm, setOppForm] = React.useState({ opportunityName: '', customerId: '', expectedAmount: '' });

  // One-click Quote from Opportunity dialog
  const [quoteFromOpp, setQuoteFromOpp] = React.useState<{ opportunityId: number; name: string } | null>(null);
  const [selectedPriceBookId, setSelectedPriceBookId] = React.useState<string>('NONE');

  const boardQuery = useQuery({
    queryKey: ['crm', 'opportunity-board'],
    queryFn: getCrmOpportunityBoard,
    enabled: tab === 'board' || tab === 'flow',
  });

  const oppsQuery = useQuery({
    queryKey: ['crm', 'opportunities', oppPage],
    queryFn: () => listCrmOpportunities({ pageNum: oppPage, pageSize: 20 }),
    enabled: tab === 'list',
  });

  const quotesQuery = useQuery({
    queryKey: ['crm', 'quotes', quoteStatus, quotePage],
    queryFn: () => listCrmQuotes({ status: quoteStatus === 'ALL' ? undefined : quoteStatus, pageNum: quotePage, pageSize: 20 }),
    enabled: tab === 'quotes',
  });

  const stagesQuery = useQuery({
    queryKey: ['crm', 'sales-stages'],
    queryFn: listCrmSalesStages,
    enabled: tab === 'stages',
  });

  const priceBooksQuery = useQuery({
    queryKey: ['crm', 'price-books', 'options'],
    queryFn: () => listCrmPriceBooks({ status: 'ACTIVE', pageNum: 1, pageSize: 50 }),
    enabled: Boolean(quoteFromOpp),
  });

  const createOppMutation = useMutation({
    mutationFn: createCrmOpportunity,
    onSuccess: () => {
      toast({ message: '商机已创建', state: 'success' });
      setCreateOppOpen(false);
      setOppForm({ opportunityName: '', customerId: '', expectedAmount: '' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunity-board'] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunities'] });
    },
  });

  const stageMutation = useMutation({
    mutationFn: ({ id, stage, version }: { id: number; stage: string; version?: number }) =>
      advanceCrmOpportunityStage(id, stage, version),
    onSuccess: () => {
      toast({ message: '商机阶段已推进', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunity-board'] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunities'] });
    },
  });

  const winMutation = useMutation({
    mutationFn: ({ id, version }: { id: number; version?: number }) => winCrmOpportunity(id, { version }),
    onSuccess: () => {
      toast({ message: '商机已赢单并自动生成 OA 合同草稿', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunity-board'] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunities'] });
    },
  });

  const genQuoteMutation = useMutation({
    mutationFn: ({ oppId, bookId }: { oppId: number; bookId?: number }) => createCrmQuoteFromOpportunity(oppId, bookId),
    onSuccess: () => {
      toast({ message: '已带入商机产品明细与价目表价格生成报价单', state: 'success' });
      setQuoteFromOpp(null);
      setTab('quotes');
      void queryClient.invalidateQueries({ queryKey: ['crm', 'quotes'] });
    },
  });

  const quoteActionMutation = useMutation({
    mutationFn: async ({ type, quote }: { type: 'SUBMIT' | 'SEND' | 'ACCEPT' | 'CONTRACT'; quote: CrmQuoteVO }) => {
      if (type === 'SUBMIT') return submitCrmQuoteApproval(quote.quoteId, quote.version);
      if (type === 'SEND') return sendCrmQuote(quote.quoteId, quote.version);
      if (type === 'ACCEPT') return acceptCrmQuote(quote.quoteId, quote.version);
      return createContractFromQuote(quote.quoteId, quote.version);
    },
    onSuccess: (_data, vars) => {
      const msgMap = {
        SUBMIT: '报价单已提交审批',
        SEND: '报价单已发送给客户',
        ACCEPT: '客户已确认接受报价',
        CONTRACT: '已按已接受报价单生成 OA 合同草稿',
      };
      toast({ message: msgMap[vars.type], state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'quotes'] });
    },
  });

  const oppColumns: CrmTableColumn<CrmOpportunityVO>[] = [
    {
      key: 'name',
      title: '商机名称 / 客户',
      width: 240,
      render: (r) => (
        <div>
          <div className="font-medium text-foreground">{r.opportunityName}</div>
          <div className="text-xs text-muted-foreground">{r.customerName || `客户 #${r.customerId}`}</div>
        </div>
      ),
    },
    { key: 'stage', title: '当前阶段', width: 120, render: (r) => <Badge tone="info">{labelOf(r.stage, CRM_STAGE_LABELS)}</Badge> },
    { key: 'amount', title: '预计金额', width: 130, align: 'right', render: (r) => <span className="tabular-nums font-medium">{fmtMoney(r.expectedAmount)}</span> },
    {
      key: 'winRate',
      title: '赢单概率',
      width: 135,
      render: (r) => {
        const rate = Math.min(100, Math.max(0, Number(r.winRate ?? 0)));
        return (
          <div className="flex items-center gap-2">
            <div className="h-1.5 w-14 overflow-hidden rounded-full bg-[#EFEFEF] dark:bg-[#27272A]">
              <div
                className="cf-viz-seg-grow h-full rounded-full bg-[#171717] dark:bg-[#FAFAFA]"
                style={{ width: `${rate}%` }}
              />
            </div>
            <span className="text-xs font-medium tabular-nums text-foreground">{rate}%</span>
          </div>
        );
      },
    },
    {
      key: 'owner',
      title: '负责人',
      width: 120,
      render: (r) =>
        r.ownerName ? (
          <div className="flex items-center gap-1.5">
            <Avatar size="xs">
              <AvatarFallback seed={r.ownerName}>{r.ownerName.slice(0, 1)}</AvatarFallback>
            </Avatar>
            <span className="truncate text-xs font-medium">{r.ownerName}</span>
          </div>
        ) : (
          '—'
        ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 280,
      pinned: 'right',
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Button
            size="sm"
            variant="ghost"
            onClick={() =>
              setDetailOpp({
                opportunityId: r.opportunityId,
                opportunityName: r.opportunityName,
                version: r.version,
              })
            }
          >
            明细/团队
          </Button>
          {r.stage !== 'WON' && r.stage !== 'LOST' && (
            <>
              <Button
                size="sm"
                variant="outline"
                onClick={() => setQuoteFromOpp({ opportunityId: r.opportunityId, name: r.opportunityName })}
              >
                <IconFileDescription className="mr-1 size-3.5" />
                生成报价
              </Button>
              <Button size="sm" onClick={() => winMutation.mutate({ id: r.opportunityId, version: r.version })}>
                <IconTrophy className="mr-1 size-3.5" />
                赢单
              </Button>
            </>
          )}
        </div>
      ),
    },
  ];

  const quoteColumns: CrmTableColumn<CrmQuoteVO>[] = [
    {
      key: 'quote',
      title: '报价单 / 商机',
      width: 240,
      render: (r) => (
        <div>
          <div className="font-medium text-foreground">{r.quoteName}</div>
          <div className="text-xs text-muted-foreground">{r.quoteNo} · {r.customerName || `客户 #${r.customerId}`}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '审批与状态',
      width: 130,
      render: (r) => {
        const instId = (r as { processInstanceId?: string; instanceId?: string }).processInstanceId
          ?? (r as { instanceId?: string }).instanceId;
        if (instId) {
          return (
            <ApprovalStatusBadge
              instanceId={instId}
              status={r.approvalStatus || r.status}
              onActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['crm'] })}
            />
          );
        }
        const meta = quoteStatusMeta[r.status] || {
          label: labelOf(r.status, COMMON_STATUS_LABELS),
          tone: 'neutral' as BadgeTone,
        };
        return <Badge tone={meta.tone}>{meta.label}</Badge>;
      },
    },
    { key: 'total', title: '报价总额', width: 130, align: 'right', render: (r) => <span className="tabular-nums font-medium">{fmtMoney(r.totalAmount)}</span> },
    { key: 'valid', title: '有效期至', width: 120, render: (r) => r.validUntil || '—' },
    {
      key: 'actions',
      title: '闭环流转（严格审批门禁）',
      width: 240,
      pinned: 'right',
      render: (r) => (
        <div className="flex items-center gap-1.5">
          {(r.status === 'DRAFT' || r.status === 'REJECTED') && (
            <Button size="sm" variant="outline" onClick={() => quoteActionMutation.mutate({ type: 'SUBMIT', quote: r })}>
              提交审批
            </Button>
          )}
          {r.status === 'APPROVED' && (
            <Button size="sm" variant="outline" onClick={() => quoteActionMutation.mutate({ type: 'SEND', quote: r })}>
              <IconSend className="mr-1 size-3.5" />
              发送客户
            </Button>
          )}
          {r.status === 'SENT' && (
            <Button size="sm" variant="outline" onClick={() => quoteActionMutation.mutate({ type: 'ACCEPT', quote: r })}>
              <IconCheck className="mr-1 size-3.5" />
              客户确认
            </Button>
          )}
          {r.status === 'ACCEPTED' && !r.contractId && (
            <Button size="sm" onClick={() => quoteActionMutation.mutate({ type: 'CONTRACT', quote: r })}>
              <IconFileInvoice className="mr-1 size-3.5" />
              转合同草稿
            </Button>
          )}
          {r.contractId && (
            <Button
              size="xs"
              variant="outline"
              onClick={() => navigate(`/office/contracts?bizId=${r.contractId}`)}
            >
              查看合同 #{r.contractId}
            </Button>
          )}
        </div>
      ),
    },
  ];

  const stageColumns: CrmTableColumn<CrmSalesStageVO>[] = [
    { key: 'sort', title: '排序', width: 70, render: (r) => r.sortNo },
    { key: 'code', title: '阶段编码', width: 140, render: (r) => <span className="font-mono text-xs">{r.stageCode}</span> },
    { key: 'name', title: '阶段名称', width: 160, render: (r) => <span className="font-medium">{r.stageName}</span> },
    { key: 'rate', title: '默认赢单率', width: 110, align: 'right', render: (r) => `${r.defaultWinRate ?? 0}%` },
    { key: 'overdue', title: '滞留预警天数', width: 120, align: 'right', render: (r) => `${r.overdueDays ?? 0} 天` },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (r) => (
        <Badge tone={r.status === 'ACTIVE' ? 'success' : 'neutral'}>
          {labelOf(r.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
  ];

  const renderCard = (card: CrmOpportunityBoardCard, currentStage: string) => {
    const rate = Math.min(100, Math.max(0, Number(card.winRate ?? 0)));
    return (
      <div
        key={card.opportunityId}
        className="space-y-2.5 rounded-[12px] border border-[#E5E5E5] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] transition-colors hover:border-[#D4D4D8] dark:border-[#2A2A2E] dark:hover:border-[#3F3F46]"
      >
        <div className="flex items-start justify-between gap-2">
          <div className="min-w-0">
            <div className="truncate text-[13.5px] font-medium text-foreground">{card.opportunityName}</div>
            <div className="mt-0.5 truncate text-[11.5px] text-muted-foreground">{card.customerName}</div>
          </div>
          {(card.stageStayDays ?? 0) >= 14 ? (
            <Badge tone="warning">滞留 {card.stageStayDays} 天</Badge>
          ) : (
            <Badge tone="neutral">{card.stageStayDays ?? 0} 天</Badge>
          )}
        </div>

        <div className="space-y-1.5">
          <div className="flex items-baseline justify-between text-xs tabular-nums">
            <span className="text-[14px] font-semibold text-foreground">{fmtMoney(card.expectedAmount)}</span>
            <span className="text-[11.5px] font-medium text-muted-foreground">{rate}% 赢率</span>
          </div>
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-[#EFEFEF] dark:bg-[#27272A]">
            <div
              className="cf-viz-seg-grow h-full rounded-full bg-[#171717] dark:bg-[#FAFAFA]"
              style={{ width: `${Math.max(8, rate)}%` }}
            />
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-1.5 border-t border-border pt-2">
          <Button
            size="xs"
            variant="ghost"
            onClick={() =>
              setDetailOpp({
                opportunityId: card.opportunityId,
                opportunityName: card.opportunityName,
                version: card.version,
              })
            }
          >
            明细/团队
          </Button>
          {currentStage !== 'WON' && currentStage !== 'LOST' && (
            <>
              <Button
                size="xs"
                variant="outline"
                onClick={() => setQuoteFromOpp({ opportunityId: card.opportunityId, name: card.opportunityName })}
              >
                生成报价
              </Button>
              {currentStage !== 'NEGOTIATION' ? (
                <Button
                  size="xs"
                  variant="ghost"
                  onClick={() =>
                    stageMutation.mutate({
                      id: card.opportunityId,
                      stage: currentStage === 'LEAD' ? 'QUALIFIED' : currentStage === 'QUALIFIED' ? 'PROPOSAL' : 'NEGOTIATION',
                      version: card.version,
                    })
                  }
                >
                  推进下阶段
                </Button>
              ) : (
                <Button
                  size="xs"
                  onClick={() => winMutation.mutate({ id: card.opportunityId, version: card.version })}
                >
                  赢单转合同
                </Button>
              )}
            </>
          )}
        </div>
      </div>
    );
  };

  const boardCols = React.useMemo(
    () => (boardQuery.data ?? []).filter((col) => col.stage !== 'LOST'),
    [boardQuery.data],
  );
  const pipelineSummary = React.useMemo(() => {
    let totalCount = 0;
    let totalAmount = 0;
    let wonAmount = 0;
    const palette = ['#2F6BFF', '#74A0FF', '#B4CBFF', '#A8A8AE', '#D4D4D8'];
    const segments: BreakdownSegment[] = boardCols.map((col, idx) => {
      totalCount += col.count;
      const amt = Number(col.totalAmount || 0);
      totalAmount += amt;
      if (col.stage === 'WON') wonAmount += amt;
      return {
        id: col.stage,
        label: col.stageLabel,
        value: col.count,
        color: palette[idx % palette.length],
      };
    });
    return { totalCount, totalAmount: Math.round(totalAmount), wonAmount: Math.round(wonAmount), segments };
  }, [boardCols]);

  const oppKpis: KpiStatItem[] = React.useMemo(
    () => [
      {
        id: 'cnt',
        label: '活跃商机总数',
        value: pipelineSummary.totalCount,
        unit: '个',
        tone: 'info',
        hint: `共 ${boardCols.length} 个推进阶段`,
        icon: <IconFlame className="size-4" stroke={1.75} />,
      },
      {
        id: 'amt',
        label: '销售管道总金额',
        value: pipelineSummary.totalAmount,
        unit: '元',
        tone: 'success',
        hint: '含当前全部推进中商机',
        icon: <IconCoin className="size-4" stroke={1.75} />,
      },
      {
        id: 'won',
        label: '已赢单总额',
        value: pipelineSummary.wonAmount,
        unit: '元',
        tone: 'warning',
        hint: '赢单自动生成 OA 合同草稿',
        icon: <IconTrophy className="size-4" stroke={1.75} />,
      },
      {
        id: 'quotes',
        label: '报价闭环单据',
        value: quotesQuery.data?.total ?? (quotesQuery.data?.items?.length ?? 0),
        unit: '份',
        tone: 'default',
        hint: '强制审批门禁保障利润红线',
        icon: <IconTrendingUp className="size-4" stroke={1.75} />,
        onClick: () => setTab('quotes'),
      },
    ],
    [pipelineSummary, boardCols.length, quotesQuery.data],
  );

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="商机漏斗与报价工作台"
        subtitle="商机一键带入产品明细与价目表生成报价单，审批通过后直转 OA 合同"
        extraLeft={
          <SegmentedControl<'board' | 'flow' | 'list' | 'quotes' | 'stages'>
            size="sm"
            value={tab}
            onChange={setTab}
            options={[
              { value: 'board', label: '商机看板', count: pipelineSummary.totalCount },
              { value: 'flow', label: '流光管线' },
              { value: 'list', label: '商机列表' },
              { value: 'quotes', label: '报价单闭环' },
              { value: 'stages', label: '销售阶段配置' },
            ]}
          />
        }
        actions={
          <div className="flex items-center gap-2">
            <Button size="default" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['crm'] })}>
              <IconRefresh className="size-3.5" />
              <span>刷新</span>
            </Button>
            <Button size="default" onClick={() => setCreateOppOpen(true)}>
              <IconPlus className="size-3.5" stroke={2} />
              <span>新建商机</span>
            </Button>
          </div>
        }
      />

      <div className="min-h-0 min-w-0 flex-1 space-y-3 overflow-y-auto p-4">
        <KpiBoard items={oppKpis} />

        {tab === 'board' ? (
          <>
            {pipelineSummary.segments.length > 0 ? (
              <CompactBreakdown
                title="销售阶段商机分布漏斗"
                subtitle="按销售阶段统计当前管道商机数量"
                unit="个"
                segments={pipelineSummary.segments}
              />
            ) : null}
            {isMobile ? (
              <div data-slot="crm-opp-mobile-stages" className="space-y-3">
                <div className="flex gap-1.5 overflow-x-auto pb-1 [scrollbar-width:none] [&::-webkit-scrollbar]:hidden">
                  {boardCols.map((col) => {
                    const activeStage = mobileStage || boardCols[0]?.stage || '';
                    const selected = activeStage === col.stage;
                    return (
                      <button
                        key={col.stage}
                        type="button"
                        onClick={() => setMobileStage(col.stage)}
                        className={cn(
                          'inline-flex min-h-10 shrink-0 cursor-pointer items-center gap-1.5 rounded-full border px-3.5 text-xs font-medium transition-colors',
                          selected
                            ? 'border-[var(--aui-primary)] bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                            : 'border-border bg-card text-foreground hover:bg-muted',
                        )}
                      >
                        <span>{col.stageLabel}</span>
                        <span className="rounded-full bg-black/10 px-1.5 py-0.5 text-[10px] tabular-nums dark:bg-white/15">
                          {col.count}
                        </span>
                      </button>
                    );
                  })}
                </div>

                {(() => {
                  const activeCol = boardCols.find((c) => c.stage === (mobileStage || boardCols[0]?.stage)) ?? boardCols[0];
                  if (!activeCol) {
                    return (
                      <div className="rounded-[12px] border border-dashed border-border py-10 text-center text-xs text-muted-foreground">
                        暂无商机阶段数据
                      </div>
                    );
                  }
                  return (
                    <div className="space-y-2.5">
                      <div className="flex items-center justify-between text-xs text-muted-foreground">
                        <span>{activeCol.stageLabel} · 共 {activeCol.count} 单</span>
                        <span className="font-mono font-medium text-foreground">{fmtMoney(activeCol.totalAmount)}</span>
                      </div>
                      {activeCol.items.length === 0 ? (
                        <div className="rounded-[12px] border border-dashed border-border bg-card py-10 text-center text-xs text-muted-foreground">
                          当前阶段暂无商机
                        </div>
                      ) : (
                        activeCol.items.map((card) => renderCard(card, activeCol.stage))
                      )}
                    </div>
                  );
                })()}
              </div>
            ) : (
            <TaskBoard
              path={['客户经营 CRM', '商机漏斗', '阶段拖拽看板']}
              statuses={boardCols.map<TaskBoardStatus>((col, idx) => ({
                id: col.stage,
                label: `${col.stageLabel} · ${fmtMoney(col.totalAmount)}`,
                dotColor:
                  col.stage === 'WON'
                    ? 'var(--aui-success)'
                    : col.stage === 'LOST'
                      ? 'var(--aui-danger)'
                      : idx === 0
                        ? 'var(--aui-blue)'
                        : 'var(--aui-indigo)',
              }))}
              tasks={boardCols.flatMap<TaskBoardCard>((col) =>
                col.items.map((card) => ({
                  id: String(card.opportunityId),
                  key: `OPP-${card.opportunityId}`,
                  title: card.opportunityName,
                  status: col.stage,
                  priority:
                    (card.stageStayDays ?? 0) >= 14
                      ? 'URGENT'
                      : (card.winRate ?? 0) >= 70
                        ? 'HIGH'
                        : 'MEDIUM',
                  assignee: card.ownerName || undefined,
                  subText: card.customerName || '签约客户',
                  metaText: `${fmtMoney(card.expectedAmount)} · 赢率 ${card.winRate ?? 0}%`,
                  payload: { card, stage: col.stage },
                })),
              )}
              primaryActionLabel="生成报价 / 赢单"
              onMoveStatus={(tbCard, nextStatus) => {
                const p = tbCard.payload as { card?: CrmOpportunityBoardCard } | undefined;
                if (!p?.card) return;
                if (nextStatus === 'WON') {
                  winMutation.mutate({ id: p.card.opportunityId, version: p.card.version });
                } else {
                  stageMutation.mutate({
                    id: p.card.opportunityId,
                    stage: nextStatus,
                    version: p.card.version,
                  });
                }
              }}
              onCardAction={(tbCard, action) => {
                const p = tbCard.payload as { card?: CrmOpportunityBoardCard; stage?: string } | undefined;
                if (!p?.card) return;
                if (action === 'primary' && p.stage === 'NEGOTIATION') {
                  winMutation.mutate({ id: p.card.opportunityId, version: p.card.version });
                } else {
                  setQuoteFromOpp({ opportunityId: p.card.opportunityId, name: p.card.opportunityName });
                }
              }}
            />
            )}
          </>
        ) : null}

        {tab === 'flow' ? (
          <div className="rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
            <div className="rounded-[14px] border border-[#E5E5E5] bg-card px-5 py-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
              <AgentCrew
                title={`商机阶段推进流光管线（${pipelineSummary.totalCount} 个活跃商机 · 点击商机卡可就地推进或生成报价）`}
                unitLabel="推进节点"
                handoffs={oppFlowHandoffs}
                root={{
                  id: 'opp-flow-root',
                  name: '销售管道总控',
                  subtitle: `总额 ${fmtMoney(pipelineSummary.totalAmount)}`,
                  status: 'active',
                  activity: `已赢单 ${fmtMoney(pipelineSummary.wonAmount)} · 覆盖 ${boardCols.length} 个阶段`,
                  progress: pipelineSummary.totalAmount > 0 ? pipelineSummary.wonAmount / pipelineSummary.totalAmount : 0.45,
                  progressLabel: `${pipelineSummary.totalCount} 个商机`,
                  children: boardCols.slice(0, 4).map((col) => ({
                    id: `opp-stage-${col.stage}`,
                    name: col.stageLabel,
                    subtitle: fmtMoney(col.totalAmount),
                    status: col.stage === 'WON' ? 'done' : col.count > 0 ? 'active' : 'idle',
                    activity: `${col.count} 个商机在此阶段推进`,
                    progress: pipelineSummary.totalCount > 0 ? col.count / pipelineSummary.totalCount : 0,
                    progressLabel: `${col.count} 单`,
                    children: col.items.slice(0, 2).map((card) => ({
                      id: `opp-card-${card.opportunityId}`,
                      name: card.opportunityName,
                      subtitle: card.customerName || '签约客户',
                      status:
                        col.stage === 'WON'
                          ? 'done'
                          : (card.stageStayDays ?? 0) >= 14
                            ? 'waiting'
                            : 'active',
                      activity: `${fmtMoney(card.expectedAmount)} · 赢率 ${card.winRate ?? 0}%`,
                      progress: Math.min(1, Math.max(0.08, Number(card.winRate ?? 0) / 100)),
                      progressLabel: `${card.winRate ?? 0}%`,
                      task: `当前阶段：${col.stageLabel} · 阶段停留 ${card.stageStayDays ?? 0} 天 · 预计成交 ${fmtMoney(card.expectedAmount)}`,
                      inspectLabel: col.stage === 'NEGOTIATION' ? '赢单转合同' : '生成报价单',
                      payload: { card, stage: col.stage },
                    })),
                  })),
                } satisfies CrewNode}
                onSteer={(node, action, msg) => {
                  const p = node.payload as { card?: CrmOpportunityBoardCard; stage?: string } | undefined;
                  if (action === 'message' && msg) {
                    const seq = ++oppFlowSeqRef.current;
                    setOppFlowHandoffs((prev) => [
                      ...prev.slice(-6),
                      { id: `of-${seq}`, from: 'opp-flow-root', to: node.id, label: msg },
                    ]);
                    toast({ message: `已记录商机跟进批注：${msg}`, state: 'success' });
                    return;
                  }
                  if (!p?.card || !p.stage) return;
                  if (action === 'approve' && p.stage !== 'WON' && p.stage !== 'LOST') {
                    const nextStage =
                      p.stage === 'LEAD' ? 'QUALIFIED' : p.stage === 'QUALIFIED' ? 'PROPOSAL' : 'NEGOTIATION';
                    const seq = ++oppFlowSeqRef.current;
                    setOppFlowHandoffs((prev) => [
                      ...prev.slice(-6),
                      { id: `of-${seq}`, from: node.id, to: `opp-stage-${nextStage}`, label: '推进阶段' },
                    ]);
                    if (p.stage === 'NEGOTIATION') {
                      winMutation.mutate({ id: p.card.opportunityId, version: p.card.version });
                    } else {
                      stageMutation.mutate({ id: p.card.opportunityId, stage: nextStage, version: p.card.version });
                    }
                  } else if (action === 'inspect') {
                    if (p.stage === 'NEGOTIATION') {
                      winMutation.mutate({ id: p.card.opportunityId, version: p.card.version });
                    } else {
                      setQuoteFromOpp({ opportunityId: p.card.opportunityId, name: p.card.opportunityName });
                    }
                  }
                }}
              />
            </div>
          </div>
        ) : null}

        {tab === 'list' ? (
          <CrmTable
            columns={oppColumns}
            data={oppsQuery.data?.items ?? []}
            rowKey={(r) => r.opportunityId}
            loading={oppsQuery.isLoading}
            footer={
              <Pagination
                pageNum={oppPage}
                pageSize={20}
                total={oppsQuery.data?.total ?? 0}
                onPageChange={setOppPage}
                className="border-t-0 px-2.5 pt-2 pb-1"
              />
            }
          />
        ) : null}

        {tab === 'quotes' ? (
          <div className="space-y-3">
            <div className="grid grid-cols-1 gap-3 lg:grid-cols-12">
              <div className="flex items-center gap-2.5 rounded-[14px] border border-[#E7E7EA] bg-card px-4 py-3 shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#27272B] lg:col-span-7">
                <span className="text-xs font-medium text-muted-foreground">筛选状态</span>
                <Select value={quoteStatus} onValueChange={(v) => { if (v) { setQuoteStatus(v); setQuotePage(1); } }}>
                  <SelectTrigger className="w-[150px]">
                    <SelectValue placeholder="报价单状态" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ALL">全部状态</SelectItem>
                    {Object.entries(quoteStatusMeta).map(([k, v]) => (
                      <SelectItem key={k} value={k}>{v.label}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              {(() => {
                const quoteItems = quotesQuery.data?.items ?? [];
                const totalQuotes = quotesQuery.data?.total ?? quoteItems.length;
                const approvedCount = quoteItems.filter(
                  (q) =>
                    q.status === 'APPROVED'
                    || q.status === 'SENT'
                    || q.status === 'ACCEPTED'
                    || Boolean(q.contractId),
                ).length;
                const contractReadyCount = quoteItems.filter(
                  (q) => q.status === 'ACCEPTED' || Boolean(q.contractId),
                ).length;
                const step1Done = totalQuotes > 0;
                const step2Done = step1Done && approvedCount > 0;
                const step3Done = step2Done && contractReadyCount > 0;
                return (
                  <ProgressTracker
                    className="lg:col-span-5"
                    title="报价闭环流转标准门禁"
                    readOnly
                    sequential
                    steps={[
                      { id: 'draft', label: '商机套用价目表生成报价草稿', done: step1Done, meta: `步骤 1 · ${totalQuotes} 份` },
                      { id: 'approve', label: '提交内部折扣红线审批通过', done: step2Done, meta: `步骤 2 · ${approvedCount} 份` },
                      { id: 'accept', label: '发送客户并确认后一键转 OA 合同', done: step3Done, meta: `步骤 3 · ${contractReadyCount} 份` },
                    ]}
                  />
                );
              })()}
            </div>
            <CrmTable
              columns={quoteColumns}
              data={quotesQuery.data?.items ?? []}
              rowKey={(r) => r.quoteId}
              loading={quotesQuery.isLoading}
              footer={
                <Pagination
                  pageNum={quotePage}
                  pageSize={20}
                  total={quotesQuery.data?.total ?? 0}
                  onPageChange={setQuotePage}
                  className="border-t-0 px-2.5 pt-2 pb-1"
                />
              }
            />
          </div>
        ) : null}

        {tab === 'stages' ? (
          <CrmTable
            columns={stageColumns}
            data={stagesQuery.data ?? []}
            rowKey={(r) => r.stageId}
            loading={stagesQuery.isLoading}
          />
        ) : null}
      </div>

      {/* 新建商机 */}
      <Dialog open={createOppOpen} onOpenChange={setCreateOppOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新建商机</DialogTitle>
          </DialogHeader>
          <div className="space-y-3">
            <Input placeholder="商机名称 *" value={oppForm.opportunityName} onChange={(e) => setOppForm((p) => ({ ...p, opportunityName: e.target.value }))} />
            <BusinessEntityPicker
              entityType="customer"
              placeholder="选择关联客户 *"
              value={oppForm.customerId ? Number(oppForm.customerId) : undefined}
              onChange={(id) => setOppForm((p) => ({ ...p, customerId: id ? String(id) : '' }))}
            />
            <Input type="number" placeholder="预计金额（元）" value={oppForm.expectedAmount} onChange={(e) => setOppForm((p) => ({ ...p, expectedAmount: e.target.value }))} />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreateOppOpen(false)}>取消</Button>
            <Button
              disabled={!oppForm.opportunityName.trim() || !oppForm.customerId}
              onClick={() =>
                createOppMutation.mutate({
                  opportunityName: oppForm.opportunityName.trim(),
                  customerId: Number(oppForm.customerId),
                  expectedAmount: oppForm.expectedAmount ? Number(oppForm.expectedAmount) : 0,
                })
              }
            >
              创建商机
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 一键商机生成报价单 */}
      <Dialog open={Boolean(quoteFromOpp)} onOpenChange={(open) => !open && setQuoteFromOpp(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>一键由商机生成报价单</DialogTitle>
            <DialogDescription>
              将自动带入「{quoteFromOpp?.name}」关联产品明细，并按所选价目表明细自动套用定价与最低折扣红线校验。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-2">
            <label className="text-xs text-muted-foreground">选择适用价目表（可选）</label>
            <Select value={selectedPriceBookId} onValueChange={(v) => { if (v) setSelectedPriceBookId(v); }}>
              <SelectTrigger>
                <SelectValue placeholder="默认使用商机明细单价" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="NONE">使用商机明细单价（不覆盖）</SelectItem>
                {(priceBooksQuery.data?.items ?? []).map((pb) => (
                  <SelectItem key={pb.priceBookId} value={String(pb.priceBookId)}>
                    {pb.bookName}（{labelOf(pb.currency || 'CNY', CURRENCY_LABELS)}）
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setQuoteFromOpp(null)}>取消</Button>
            <Button
              disabled={genQuoteMutation.isPending}
              onClick={() =>
                quoteFromOpp &&
                genQuoteMutation.mutate({
                  oppId: quoteFromOpp.opportunityId,
                  bookId: selectedPriceBookId === 'NONE' ? undefined : Number(selectedPriceBookId),
                })
              }
            >
              立即生成报价单
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <CrmOpportunityDetailSheet opportunity={detailOpp} onClose={() => setDetailOpp(null)} />
    </div>
  );
}

export default CrmOpportunityQuotePage;
