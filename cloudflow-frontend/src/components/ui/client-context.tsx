import * as React from 'react';
import {
  IconBuilding,
  IconChevronDown,
  IconClock,
  IconFileText,
  IconPlus,
  IconSearch,
  IconSend,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { NumberTicker } from '@/components/ui/number-ticker';
import { Button } from '@/components/ui/button';

/* 1:1 移植 affectui Client Context：
 * 客户切换器 + 实时经营 KPI 卡片组 + 可检索可筛选的共享跟进与业务上下文时间轴。
 */

export interface ClientContextKpi {
  id: string;
  label: string;
  value: number | string;
  hint?: string;
  format?: (val: number) => string;
}

export interface ClientContextTimelineEntry {
  id: string;
  kind: 'note' | 'opportunity' | 'contract' | 'ticket';
  title: string;
  detail?: string;
  author?: string;
  time?: string;
  badge?: string;
}

export interface ClientContextItem {
  id: string;
  name: string;
  meta: string;
  levelLabel?: string;
  healthLabel?: string;
  kpis: ClientContextKpi[];
  entries: ClientContextTimelineEntry[];
}

export interface ClientContextProps {
  clients: ClientContextItem[];
  selectedClientId?: string | null;
  onSelectClient: (id: string) => void;
  onOpenFullDrawer?: (id: string) => void;
  onCreateClient?: () => void;
  onAddNote?: (clientId: string, text: string) => void;
  className?: string;
}

const ENTRY_KIND_LABEL: Record<ClientContextTimelineEntry['kind'], string> = {
  note: '跟进记录',
  opportunity: '商机进展',
  contract: '合同回款',
  ticket: '服务工单',
};

export function ClientContext({
  clients,
  selectedClientId,
  onSelectClient,
  onOpenFullDrawer,
  onCreateClient,
  onAddNote,
  className,
}: ClientContextProps) {
  const [switcherOpen, setSwitcherOpen] = React.useState(false);
  const [clientSearch, setClientSearch] = React.useState('');
  const [entrySearch, setEntrySearch] = React.useState('');
  const [kindFilter, setKindFilter] = React.useState<'all' | ClientContextTimelineEntry['kind']>('all');
  const [noteDraft, setNoteDraft] = React.useState('');
  const [localNotes, setLocalNotes] = React.useState<Record<string, ClientContextTimelineEntry[]>>({});

  const activeClient =
    clients.find((c) => c.id === selectedClientId) ?? clients[0] ?? null;

  const filteredClients = React.useMemo(() => {
    const kw = clientSearch.trim().toLowerCase();
    if (!kw) return clients;
    return clients.filter((c) => c.name.toLowerCase().includes(kw) || c.meta.toLowerCase().includes(kw));
  }, [clients, clientSearch]);

  const combinedEntries = React.useMemo(() => {
    if (!activeClient) return [];
    const base = [...(localNotes[activeClient.id] ?? []), ...activeClient.entries];
    const kw = entrySearch.trim().toLowerCase();
    return base.filter((e) => {
      if (kindFilter !== 'all' && e.kind !== kindFilter) return false;
      if (!kw) return true;
      return (
        e.title.toLowerCase().includes(kw) ||
        (e.detail || '').toLowerCase().includes(kw) ||
        (e.author || '').toLowerCase().includes(kw)
      );
    });
  }, [activeClient, localNotes, entrySearch, kindFilter]);

  if (!activeClient) {
    return (
      <div className={cn('ui-cc', className)}>
        <div className="rounded-[14px] bg-[var(--aui-surface)] px-6 py-12 text-center text-[13px] text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)]">
          当前筛选下暂无客户档案
        </div>
      </div>
    );
  }

  return (
    <section
      data-slot="client-context"
      aria-label={`${activeClient.name} 客户上下文空间`}
      className={cn('ui-cc space-y-2', className)}
    >
      {/* 顶部客户切换器与快捷操作 */}
      <div className="relative flex flex-wrap items-center justify-between gap-2 rounded-[14px] bg-[var(--aui-surface)] px-4 py-3 shadow-[var(--aui-shadow-card)]">
        <div className="relative flex min-w-0 items-center gap-2.5">
          <button
            type="button"
            onClick={() => setSwitcherOpen((v) => !v)}
            className="flex min-w-0 cursor-pointer items-center gap-2.5 rounded-[10px] px-2 py-1 text-left transition-colors hover:bg-[var(--aui-subtle)]"
          >
            <span className="grid size-8 shrink-0 place-items-center rounded-[9px] bg-[var(--aui-subtle)] text-[var(--aui-ink)]">
              <IconBuilding className="size-4" stroke={1.8} />
            </span>
            <div className="min-w-0">
              <div className="flex items-center gap-1.5">
                <span className="truncate text-[14px] font-semibold text-[var(--aui-ink)]">
                  {activeClient.name}
                </span>
                <IconChevronDown className="size-3.5 shrink-0 text-[var(--aui-muted)]" stroke={1.8} />
              </div>
              <div className="truncate text-[11.5px] text-[var(--aui-muted)]">{activeClient.meta}</div>
            </div>
          </button>

          {activeClient.levelLabel ? (
            <span className="hidden rounded-full bg-[var(--aui-subtle)] px-2.5 py-0.5 text-[11px] font-medium text-[var(--aui-ink)] sm:inline-flex">
              {activeClient.levelLabel}
            </span>
          ) : null}
          {activeClient.healthLabel ? (
            <span className="hidden rounded-full bg-[var(--aui-success-soft)] px-2.5 py-0.5 text-[11px] font-medium text-[var(--aui-success)] sm:inline-flex">
              {activeClient.healthLabel}
            </span>
          ) : null}

          {switcherOpen ? (
            <div className="absolute top-[calc(100%+8px)] left-0 z-30 w-80 max-w-[calc(100vw-32px)] rounded-[14px] bg-[var(--aui-overlay)] p-2 shadow-[var(--aui-shadow-popover)]">
              <div className="relative mb-2">
                <IconSearch className="pointer-events-none absolute top-2 left-2.5 size-3.5 text-[var(--aui-muted)]" />
                <input
                  autoFocus
                  value={clientSearch}
                  onChange={(e) => setClientSearch(e.target.value)}
                  placeholder="快速切换客户档案…"
                  className="h-8 w-full rounded-[8px] bg-[var(--aui-subtle)] pr-2.5 pl-8 text-[12px] text-[var(--aui-ink)] outline-none"
                />
              </div>
              <div className="max-h-60 space-y-0.5 overflow-y-auto">
                {filteredClients.slice(0, 20).map((c) => (
                  <button
                    key={c.id}
                    type="button"
                    onClick={() => {
                      onSelectClient(c.id);
                      setSwitcherOpen(false);
                    }}
                    className={cn(
                      'flex w-full cursor-pointer items-center justify-between gap-2 rounded-[8px] px-2.5 py-2 text-left text-[12.5px] transition-colors',
                      c.id === activeClient.id
                        ? 'bg-[var(--aui-subtle)] font-semibold text-[var(--aui-ink)]'
                        : 'text-[var(--aui-ink)] hover:bg-[var(--aui-subtle)]/70',
                    )}
                  >
                    <div className="min-w-0">
                      <div className="truncate">{c.name}</div>
                      <div className="truncate text-[11px] text-[var(--aui-muted)]">{c.meta}</div>
                    </div>
                  </button>
                ))}
              </div>
              {onCreateClient ? (
                <button
                  type="button"
                  onClick={() => {
                    setSwitcherOpen(false);
                    onCreateClient();
                  }}
                  className="mt-2 flex h-8 w-full cursor-pointer items-center justify-center gap-1 rounded-[8px] border border-dashed border-[var(--aui-border-strong)] text-[12px] font-medium text-[var(--aui-ink)] hover:bg-[var(--aui-subtle)]"
                >
                  <IconPlus className="size-3.5" />
                  <span>新建客户档案</span>
                </button>
              ) : null}
            </div>
          ) : null}
        </div>

        <div className="flex items-center gap-2">
          {onOpenFullDrawer ? (
            <Button size="sm" onClick={() => onOpenFullDrawer(activeClient.id)}>
              打开完整 360 档案抽屉
            </Button>
          ) : null}
        </div>
      </div>

      {/* 客户实时 KPI 行 */}
      <div className="grid grid-cols-2 gap-2 lg:grid-cols-4">
        {activeClient.kpis.map((kpi) => (
          <div
            key={kpi.id}
            className="rounded-[13px] bg-[var(--aui-surface)] px-4 py-3 shadow-[var(--aui-shadow-card)]"
          >
            <div className="truncate text-[12px] text-[var(--aui-muted)]">{kpi.label}</div>
            <div className="mt-1 text-[20px] font-semibold leading-none tracking-[-0.02em] text-[var(--aui-ink)] tabular-nums">
              {typeof kpi.value === 'number' ? (
                <NumberTicker value={kpi.value} format={kpi.format} />
              ) : (
                kpi.value
              )}
            </div>
            {kpi.hint ? (
              <div className="mt-1 truncate text-[11px] text-[var(--aui-muted)]">{kpi.hint}</div>
            ) : null}
          </div>
        ))}
      </div>

      {/* 共享上下文时间轴 + 快捷速记栏 */}
      <div className="rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)]">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
          <div className="inline-flex flex-wrap rounded-[9px] bg-[var(--aui-subtle)] p-0.5">
            {(['all', 'note', 'opportunity', 'contract', 'ticket'] as const).map((k) => (
              <button
                key={k}
                type="button"
                onClick={() => setKindFilter(k)}
                className={cn(
                  'h-7 cursor-pointer rounded-[7px] px-2.5 text-[12px] font-medium transition-all',
                  kindFilter === k
                    ? 'bg-[var(--aui-surface)] text-[var(--aui-ink)] shadow-[var(--aui-shadow-card)]'
                    : 'text-[var(--aui-muted)] hover:text-[var(--aui-ink)]',
                )}
              >
                {k === 'all' ? '全部上下文' : ENTRY_KIND_LABEL[k]}
              </button>
            ))}
          </div>

          <label className="relative flex items-center">
            <IconSearch className="pointer-events-none absolute left-2.5 size-3.5 text-[var(--aui-muted)]" />
            <input
              value={entrySearch}
              onChange={(e) => setEntrySearch(e.target.value)}
              placeholder="检索跟进记录、合同或商机…"
              className="h-7 w-56 rounded-[8px] bg-[var(--aui-subtle)] pr-2.5 pl-8 text-[12px] text-[var(--aui-ink)] outline-none placeholder:text-[var(--aui-placeholder)]"
            />
          </label>
        </div>

        {/* 速记输入栏 */}
        <form
          onSubmit={(e) => {
            e.preventDefault();
            const text = noteDraft.trim();
            if (!text) return;
            const entry: ClientContextTimelineEntry = {
              id: `local-${Date.now()}`,
              kind: 'note',
              title: text,
              author: '我',
              time: '刚刚',
              badge: '即时速记',
            };
            setLocalNotes((prev) => ({
              ...prev,
              [activeClient.id]: [entry, ...(prev[activeClient.id] ?? [])],
            }));
            onAddNote?.(activeClient.id, text);
            setNoteDraft('');
          }}
          className="mb-3 flex items-center gap-2 rounded-[10px] bg-[var(--aui-subtle)] p-1.5"
        >
          <input
            value={noteDraft}
            onChange={(e) => setNoteDraft(e.target.value)}
            placeholder={`为「${activeClient.name}」补充一条协同跟进备忘…`}
            className="h-8 flex-1 bg-transparent px-2 text-[12.5px] text-[var(--aui-ink)] outline-none placeholder:text-[var(--aui-placeholder)]"
          />
          <Button type="submit" size="xs" disabled={!noteDraft.trim()}>
            <IconSend className="size-3.5" stroke={1.8} />
            <span>记录</span>
          </Button>
        </form>

        {combinedEntries.length === 0 ? (
          <div className="py-8 text-center text-[12.5px] text-[var(--aui-muted)]">
            暂无该分类下的客户上下文记录
          </div>
        ) : (
          <div className="space-y-2">
            {combinedEntries.slice(0, 12).map((entry) => (
              <div
                key={entry.id}
                className="flex items-start justify-between gap-3 rounded-[11px] bg-[var(--aui-subtle)]/60 px-3.5 py-2.5"
              >
                <div className="flex min-w-0 items-start gap-2.5">
                  <span className="mt-0.5 grid size-6 shrink-0 place-items-center rounded-[7px] bg-[var(--aui-surface)] text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)]">
                    <IconFileText className="size-3.5" stroke={1.8} />
                  </span>
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="text-[13px] font-medium text-[var(--aui-ink)]">{entry.title}</span>
                      <span className="rounded-full bg-[var(--aui-surface)] px-2 py-0.5 text-[10.5px] text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)]">
                        {entry.badge || ENTRY_KIND_LABEL[entry.kind]}
                      </span>
                    </div>
                    {entry.detail ? (
                      <p className="mt-0.5 text-[12px] text-[var(--aui-muted)]">{entry.detail}</p>
                    ) : null}
                  </div>
                </div>
                <div className="flex shrink-0 items-center gap-1 text-[11px] text-[var(--aui-muted)] tabular-nums">
                  <IconClock className="size-3" stroke={1.7} />
                  <span>{entry.time || '近期'}</span>
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </section>
  );
}
