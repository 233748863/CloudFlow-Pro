import * as React from 'react';
import {
  IconBuilding,
  IconChevronDown,
  IconChevronRight,
  IconTrendingUp,
  IconUser,
  IconUsers,
} from '@tabler/icons-react';
import type { CrmCustomerListItem } from '@/services/crm/customers';
import type { CrmCustomFieldDefVO, CustomFieldValueItem } from '@/services/crm/metadataViews';
import { CRM_CUSTOMER_LEVEL_LABELS, labelOf } from '@/lib/enum-labels';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';

interface KanbanColumnBucket {
  key: string;
  title: string;
  tone: BadgeTone;
  items: CrmCustomerListItem[];
  totalOpportunityAmount: number;
  totalReceivableAmount: number;
}

function formatAmount(raw?: string | number | null): string {
  const num = Number(raw ?? 0);
  if (!Number.isFinite(num) || num === 0) return '¥0';
  if (Math.abs(num) >= 10000) {
    return `¥${(num / 10000).toFixed(2)}万`;
  }
  return `¥${num.toLocaleString('zh-CN', { maximumFractionDigits: 2 })}`;
}

function toValidTone(raw?: string): BadgeTone {
  if (
    raw === 'info' ||
    raw === 'success' ||
    raw === 'warning' ||
    raw === 'danger' ||
    raw === 'purple' ||
    raw === 'neutral'
  ) {
    return raw;
  }
  return 'info';
}

function normalizeHealthKey(raw?: string): string {
  const upper = (raw || '').toUpperCase();
  if (upper === 'HEALTHY' || upper === 'GREEN' || upper === 'GOOD') return 'HEALTHY';
  if (upper === 'WARNING' || upper === 'YELLOW' || upper === 'ATTENTION') return 'WARNING';
  if (upper === 'RISK' || upper === 'HIGH_RISK' || upper === 'RED' || upper === 'DANGER') return 'RISK';
  return 'UNSET';
}

function normalizeCreditKey(raw?: string): string {
  const upper = (raw || '').toUpperCase();
  if (!upper) return 'UNSET';
  if (upper === 'ACTIVE' || upper === 'NORMAL' || upper === 'APPROVED' || upper === 'ENABLED') {
    return 'ACTIVE';
  }
  if (upper === 'WARNING') return 'WARNING';
  if (upper === 'PENDING' || upper === 'APPROVING' || upper === 'SUBMITTED') return 'PENDING';
  if (upper === 'FROZEN' || upper === 'BLOCKED' || upper === 'OVERDUE' || upper === 'REJECTED') {
    return 'RISK';
  }
  return 'UNSET';
}

function buildColumns(
  items: CrmCustomerListItem[],
  groupByField: string,
  fields: CrmCustomFieldDefVO[],
  customValueMatrix: Record<number, Record<string, CustomFieldValueItem>>,
): KanbanColumnBucket[] {
  const buckets = new Map<string, KanbanColumnBucket>();

  const ensureBucket = (key: string, title: string, tone: BadgeTone): KanbanColumnBucket => {
    const existing = buckets.get(key);
    if (existing) return existing;
    const created: KanbanColumnBucket = {
      key,
      title,
      tone,
      items: [],
      totalOpportunityAmount: 0,
      totalReceivableAmount: 0,
    };
    buckets.set(key, created);
    return created;
  };

  if (groupByField.startsWith('cf.')) {
    const fieldKey = groupByField.slice(3);
    const fieldDef = fields.find((f) => f.fieldKey === fieldKey);
    if (fieldDef?.fieldType === 'SELECT') {
      for (const opt of fieldDef.options) {
        ensureBucket(opt.value, opt.label, toValidTone(opt.color));
      }
      ensureBucket('__EMPTY__', '未设置', 'neutral');
    } else if (fieldDef?.fieldType === 'BOOLEAN') {
      ensureBucket('true', '是', 'success');
      ensureBucket('false', '否', 'neutral');
      ensureBucket('__EMPTY__', '未设置', 'warning');
    } else {
      ensureBucket('__EMPTY__', '未设置', 'neutral');
    }

    for (const row of items) {
      const recordVals = customValueMatrix[row.customerId];
      const cell = recordVals?.[fieldKey];
      let targetKey = '__EMPTY__';
      if (fieldDef?.fieldType === 'BOOLEAN') {
        if (cell?.boolValue === true) targetKey = 'true';
        else if (cell?.boolValue === false) targetKey = 'false';
      } else if (cell?.textValue) {
        targetKey = cell.textValue;
        if (!buckets.has(targetKey)) {
          ensureBucket(targetKey, cell.displayValue || targetKey, 'info');
        }
      }
      const bucket = ensureBucket(targetKey, targetKey === '__EMPTY__' ? '未设置' : targetKey, 'neutral');
      bucket.items.push(row);
      bucket.totalOpportunityAmount += Number(row.openOpportunityAmount ?? 0);
      bucket.totalReceivableAmount += Number(row.outstandingReceivableAmount ?? 0);
    }
    return Array.from(buckets.values());
  }

  if (groupByField === 'healthLevel') {
    ensureBucket('HEALTHY', '健康客户', 'success');
    ensureBucket('WARNING', '关注预警', 'warning');
    ensureBucket('RISK', '高风险客户', 'danger');
    ensureBucket('UNSET', '未评估', 'neutral');

    for (const row of items) {
      const key = normalizeHealthKey(row.healthLevel);
      const bucket = buckets.get(key) ?? ensureBucket('UNSET', '未评估', 'neutral');
      bucket.items.push(row);
      bucket.totalOpportunityAmount += Number(row.openOpportunityAmount ?? 0);
      bucket.totalReceivableAmount += Number(row.outstandingReceivableAmount ?? 0);
    }
    return Array.from(buckets.values());
  }

  if (groupByField === 'creditStatus') {
    ensureBucket('ACTIVE', '授信正常', 'success');
    ensureBucket('PENDING', '审批中', 'info');
    ensureBucket('WARNING', '授信预警', 'warning');
    ensureBucket('RISK', '冻结 / 逾期', 'danger');
    ensureBucket('UNSET', '未授信', 'neutral');

    for (const row of items) {
      const key = normalizeCreditKey(row.creditStatus);
      const bucket = buckets.get(key) ?? ensureBucket('UNSET', '未授信', 'neutral');
      bucket.items.push(row);
      bucket.totalOpportunityAmount += Number(row.openOpportunityAmount ?? 0);
      bucket.totalReceivableAmount += Number(row.outstandingReceivableAmount ?? 0);
    }
    return Array.from(buckets.values());
  }

  // 默认按客户分层 levelCode 分列
  ensureBucket('VIP', 'VIP 战略客户', 'purple');
  ensureBucket('A', 'A 级（重点）', 'purple');
  ensureBucket('B', 'B 级（成长）', 'info');
  ensureBucket('C', 'C 级（普通）', 'neutral');
  ensureBucket('OTHER', '其他 / 未分层', 'neutral');

  for (const row of items) {
    const code = (row.levelCode || '').toUpperCase();
    const key = code === 'VIP' || code === 'KA' || code === 'S'
      ? 'VIP'
      : code === 'A' || code === 'B' || code === 'C'
        ? code
        : 'OTHER';
    const bucket = buckets.get(key) ?? ensureBucket('OTHER', '其他 / 未分层', 'neutral');
    bucket.items.push(row);
    bucket.totalOpportunityAmount += Number(row.openOpportunityAmount ?? 0);
    bucket.totalReceivableAmount += Number(row.outstandingReceivableAmount ?? 0);
  }
  return Array.from(buckets.values());
}

export interface CrmDynamicKanbanViewProps {
  items: CrmCustomerListItem[];
  loading?: boolean;
  layout?: 'KANBAN' | 'GROUPED';
  groupByField: string;
  fields: CrmCustomFieldDefVO[];
  visibleCustomFieldKeys: string[];
  customValueMatrix: Record<number, Record<string, CustomFieldValueItem>>;
  onSelectCustomer: (customerId: number) => void;
}

export function CrmDynamicKanbanView({
  items,
  loading = false,
  layout = 'KANBAN',
  groupByField,
  fields,
  visibleCustomFieldKeys,
  customValueMatrix,
  onSelectCustomer,
}: CrmDynamicKanbanViewProps) {
  const [collapsedGroups, setCollapsedGroups] = React.useState<Record<string, boolean>>({});

  const columns = React.useMemo(
    () => buildColumns(items, groupByField, fields, customValueMatrix),
    [items, groupByField, fields, customValueMatrix],
  );

  const cardPreviewFields = React.useMemo(() => {
    const picked = fields.filter(
      (f) => f.status === 'ACTIVE' && (visibleCustomFieldKeys.includes(f.fieldKey) || f.defaultVisibleFlag),
    );
    return picked.slice(0, 3);
  }, [fields, visibleCustomFieldKeys]);

  if (loading) {
    return (
      <div className="grid grid-cols-1 gap-3 md:grid-cols-3 lg:grid-cols-4">
        {Array.from({ length: 4 }).map((_, idx) => (
          <Skeleton key={idx} className="h-[340px] rounded-[16px]" />
        ))}
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <div className="rounded-[16px] border border-border bg-card py-12">
        <Empty>
          <EmptyIcon>
            <IconBuilding className="size-5" stroke={1.75} />
          </EmptyIcon>
          <EmptyTitle>当前筛选条件下暂无客户数据</EmptyTitle>
          <EmptyDescription>可尝试切换视图、调整自定义字段筛选条件，或切换到「全部」查看客户。</EmptyDescription>
        </Empty>
      </div>
    );
  }

  if (layout === 'GROUPED') {
    return (
      <div className="space-y-3">
        {columns.map((col) => {
          const isCollapsed = Boolean(collapsedGroups[col.key]);
          return (
            <div
              key={col.key}
              className="rounded-[16px] bg-[#F0F0F0] p-1 dark:bg-[#161618]"
            >
              <button
                type="button"
                onClick={() =>
                  setCollapsedGroups((prev) => ({ ...prev, [col.key]: !prev[col.key] }))
                }
                className="flex w-full cursor-pointer flex-wrap items-center justify-between gap-2 px-3 py-2 text-left"
              >
                <div className="flex items-center gap-2">
                  {isCollapsed ? (
                    <IconChevronRight className="size-4 text-muted-foreground" stroke={1.8} />
                  ) : (
                    <IconChevronDown className="size-4 text-muted-foreground" stroke={1.8} />
                  )}
                  <Badge tone={col.tone} dot size="md">
                    {col.title}
                  </Badge>
                  <span className="text-xs font-medium text-foreground tabular-nums">
                    {col.items.length} 家客户
                  </span>
                </div>
                <div className="flex items-center gap-3 text-xs text-muted-foreground tabular-nums">
                  <span>
                    在途商机：<strong className="font-semibold text-foreground">{formatAmount(col.totalOpportunityAmount)}</strong>
                  </span>
                  <span>
                    待回款：<strong className="font-semibold text-foreground">{formatAmount(col.totalReceivableAmount)}</strong>
                  </span>
                </div>
              </button>

              {!isCollapsed ? (
                <div className="divide-y divide-border overflow-hidden rounded-[12px] border border-[#E5E5E5] bg-card dark:border-[#2A2A2E]">
                  {col.items.length === 0 ? (
                    <div className="py-5 text-center text-xs text-muted-foreground">该分组暂无客户</div>
                  ) : (
                    col.items.map((row) => {
                      const recVals = customValueMatrix[row.customerId];
                      return (
                        <div
                          key={row.customerId}
                          onClick={() => onSelectCustomer(row.customerId)}
                          className="flex cursor-pointer flex-wrap items-center justify-between gap-3 px-4 py-2.5 text-xs transition-colors hover:bg-muted/50"
                        >
                          <div className="flex min-w-0 items-center gap-2.5">
                            <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] bg-primary/10 text-xs font-semibold text-primary">
                              {row.customerName.slice(0, 1)}
                            </span>
                            <div className="min-w-0">
                              <div className="flex items-center gap-1.5">
                                <span className="truncate font-medium text-foreground">
                                  {row.customerName}
                                </span>
                                <Badge tone="neutral">
                                  {labelOf(row.levelCode, CRM_CUSTOMER_LEVEL_LABELS, '普通')}
                                </Badge>
                              </div>
                              <div className="truncate text-[11px] text-muted-foreground">
                                {row.ownerName || '公海待领'}
                                {row.industry ? ` · ${row.industry}` : ''}
                              </div>
                            </div>
                          </div>

                          <div className="flex flex-wrap items-center gap-3 tabular-nums">
                            {cardPreviewFields.map((f) => {
                              const cell = recVals?.[f.fieldKey];
                              if (!cell?.displayValue) return null;
                              return (
                                <span
                                  key={f.fieldKey}
                                  className="inline-flex items-center gap-1 rounded-[6px] bg-slate-100 px-2 py-0.5 text-[11px] text-slate-700 dark:bg-muted dark:text-foreground"
                                >
                                  <span className="text-muted-foreground">{f.fieldLabel}:</span>
                                  <span className="font-medium">{cell.displayValue}</span>
                                </span>
                              );
                            })}
                            <span className="font-semibold text-foreground">
                              {formatAmount(row.openOpportunityAmount)}
                            </span>
                            <IconChevronRight className="size-3.5 text-muted-foreground" stroke={1.75} />
                          </div>
                        </div>
                      );
                    })
                  )}
                </div>
              ) : null}
            </div>
          );
        })}
      </div>
    );
  }

  return (
    <div className="flex min-h-0 flex-1 gap-3 overflow-x-auto pb-2">
      {columns.map((col) => (
        <div
          key={col.key}
          className="flex w-[308px] shrink-0 flex-col rounded-[16px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]"
        >
          {/* 列头统计：分组标题 + 客户数 + 在途商机总额 */}
          <div className="space-y-1.5 px-2.5 py-2">
            <div className="flex items-center justify-between gap-2">
              <Badge tone={col.tone} dot size="md">
                {col.title}
              </Badge>
              <span className="rounded-full bg-card px-2 py-0.5 text-[11px] font-semibold text-foreground tabular-nums">
                {col.items.length} 家
              </span>
            </div>
            <div className="flex items-center justify-between text-[11px] text-muted-foreground tabular-nums">
              <span className="inline-flex items-center gap-1">
                <IconTrendingUp className="size-3 text-primary" stroke={1.8} />
                商机额
              </span>
              <span className="font-semibold text-foreground">
                {formatAmount(col.totalOpportunityAmount)}
              </span>
            </div>
          </div>

          {/* 卡片列表 */}
          <div className="flex flex-1 flex-col gap-2 overflow-y-auto px-0.5 pb-0.5">
            {col.items.length === 0 ? (
              <div className="rounded-[12px] border border-dashed border-border/80 bg-card/60 py-8 text-center text-[11.5px] text-muted-foreground">
                暂无客户卡片
              </div>
            ) : (
              col.items.map((row) => {
                const recVals = customValueMatrix[row.customerId];
                return (
                  <div
                    key={row.customerId}
                    onClick={() => onSelectCustomer(row.customerId)}
                    className="group cursor-pointer rounded-[12px] border border-[#E5E5E5] bg-card p-3 shadow-[0_1px_2px_rgba(0,0,0,0.03)] transition-all hover:border-primary/40 hover:shadow-[0_4px_12px_rgba(0,0,0,0.06)] dark:border-[#2A2A2E]"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex min-w-0 items-center gap-2">
                        <span className="flex size-7 shrink-0 items-center justify-center rounded-[7px] bg-primary/10 text-xs font-semibold text-primary">
                          {row.customerName.slice(0, 1)}
                        </span>
                        <div className="min-w-0">
                          <div className="truncate text-[13px] font-semibold text-foreground group-hover:text-primary">
                            {row.customerName}
                          </div>
                          <div className="truncate text-[11px] text-muted-foreground">
                            {row.customerCode || `#${row.customerId}`}
                            {row.industry ? ` · ${row.industry}` : ''}
                          </div>
                        </div>
                      </div>
                      {row.poolFlag === '1' ? <Badge tone="warning">公海</Badge> : null}
                    </div>

                    {cardPreviewFields.length > 0 ? (
                      <div className="mt-2.5 flex flex-wrap gap-1">
                        {cardPreviewFields.map((field) => {
                          const val = recVals?.[field.fieldKey];
                          if (!val?.displayValue) return null;
                          return (
                            <span
                              key={field.fieldKey}
                              className="inline-flex max-w-full items-center gap-1 rounded-[5px] bg-slate-100/90 px-1.5 py-0.5 text-[10.5px] text-slate-700 dark:bg-muted dark:text-foreground"
                            >
                              <span className="shrink-0 text-muted-foreground">{field.fieldLabel}:</span>
                              <span className="truncate font-medium">{val.displayValue}</span>
                            </span>
                          );
                        })}
                      </div>
                    ) : null}

                    <div className="mt-2.5 flex items-center justify-between border-t border-border/70 pt-2 text-[11.5px] text-muted-foreground tabular-nums">
                      <span className="inline-flex items-center gap-1 truncate">
                        <IconUser className="size-3 shrink-0" stroke={1.75} />
                        <span className="truncate">{row.ownerName || '公海未认领'}</span>
                      </span>
                      <div className="flex shrink-0 items-center gap-2">
                        <span className="inline-flex items-center gap-0.5">
                          <IconUsers className="size-3" stroke={1.75} />
                          {row.contactCount}
                        </span>
                        <span className="font-semibold text-foreground">
                          {formatAmount(row.openOpportunityAmount)}
                        </span>
                      </div>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      ))}
    </div>
  );
}
