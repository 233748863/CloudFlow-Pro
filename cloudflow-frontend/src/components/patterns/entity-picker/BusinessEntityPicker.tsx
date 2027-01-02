import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  IconCheck,
  IconChevronDown,
  IconLoader2,
  IconSearch,
  IconX,
} from '@tabler/icons-react';
import { Input } from '@/components/ui/input';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { cn } from '@/lib/utils';
import { http } from '@/services/http';

export type BusinessEntityType =
  | 'customer'
  | 'contact'
  | 'contract'
  | 'project'
  | 'budget'
  | 'payment'
  | 'trip'
  | 'invoice'
  | 'supplier'
  | 'product';

export interface BusinessEntityOption {
  id: number;
  label: string;
  subText?: string;
  raw?: Record<string, unknown>;
}

const ENTITY_PLACEHOLDERS: Record<BusinessEntityType, string> = {
  customer: '搜索并选择客户…',
  contact: '搜索并选择客户联系人…',
  contract: '搜索并选择合同…',
  project: '搜索并选择项目…',
  budget: '搜索并选择预算计划…',
  payment: '搜索并选择付款单…',
  trip: '搜索并选择出差申请单…',
  invoice: '搜索并选择 OA 发票…',
  supplier: '搜索并选择供应商…',
  product: '搜索并选择产品…',
};

function extractRows(res: unknown): Record<string, unknown>[] {
  if (Array.isArray(res)) return res as Record<string, unknown>[];
  if (res && typeof res === 'object') {
    const rec = res as Record<string, unknown>;
    if (Array.isArray(rec.items)) return rec.items as Record<string, unknown>[];
    if (Array.isArray(rec.records)) return rec.records as Record<string, unknown>[];
    if (Array.isArray(rec.rows)) return rec.rows as Record<string, unknown>[];
    if (Array.isArray(rec.list)) return rec.list as Record<string, unknown>[];
  }
  return [];
}

async function fetchEntityOptions(
  entityType: BusinessEntityType,
  keyword: string,
): Promise<BusinessEntityOption[]> {
  const kw = keyword || undefined;
  switch (entityType) {
    case 'customer': {
      const res = await http.get<unknown>('/crm/customers', {
        params: { keyword: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.customerId ?? r.id ?? 0),
          label: String(r.customerName || `客户 #${r.customerId ?? r.id}`),
          subText: [r.customerCode, r.industry, r.ownerName].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'contact': {
      const res = await http.get<unknown>('/auth/system/portal-user/contacts', {
        params: { keyword: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.contactId ?? r.id ?? 0),
          label: String(r.contactName || r.name || `联系人 #${r.contactId ?? r.id}`),
          subText: [r.customerName, r.emailMask || r.email, r.phone].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'contract': {
      const res = await http.get<unknown>('/oa/contract/list', {
        params: { keyword: kw, contractName: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.contractId ?? r.id ?? 0),
          label: String(r.contractName || r.title || `合同 #${r.contractId ?? r.id}`),
          subText: [r.contractNo, r.counterpartyName || r.customerName].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'project': {
      const res = await http.get<unknown>('/oa/project/list', {
        params: { keyword: kw, projectName: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.projectId ?? r.id ?? 0),
          label: String(r.projectName || `项目 #${r.projectId ?? r.id}`),
          subText: [r.projectCode, r.managerName].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'budget': {
      const res = await http.get<unknown>('/oa/budget/plan/list', {
        params: { keyword: kw, planName: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.planId ?? r.budgetId ?? r.id ?? 0),
          label: String(r.planName || r.budgetName || r.subjectName || `预算计划 #${r.planId ?? r.id}`),
          subText: [r.planNo, r.deptName, r.fiscalYear].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'payment': {
      const res = await http.get<unknown>('/oa/payment/request/list', {
        params: { keyword: kw, title: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.paymentId ?? r.id ?? 0),
          label: String(r.title || r.paymentNo || `付款单 #${r.paymentId ?? r.id}`),
          subText: [r.paymentNo, r.payeeName, r.amount != null ? `¥${r.amount}` : '']
            .filter(Boolean)
            .join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'trip': {
      const res = await http.get<unknown>('/oa/business-trip/list', {
        params: { keyword: kw, destination: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.tripId ?? r.id ?? 0),
          label: String(
            r.destination
              ? `${r.destination} (${r.startDate ?? ''}~${r.endDate ?? ''})`
              : r.tripNo || `出差单 #${r.tripId ?? r.id}`,
          ),
          subText: [r.tripNo, r.applicantName, r.purpose].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'invoice': {
      const res = await http.get<unknown>('/oa/invoice/list', {
        params: { keyword: kw, invoiceNo: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.invoiceId ?? r.id ?? 0),
          label: String(r.invoiceNo ? `${r.invoiceNo} · ${r.counterpartyName || ''}` : `发票 #${r.invoiceId ?? r.id}`),
          subText: [r.direction, r.totalAmount != null ? `¥${r.totalAmount}` : '', r.invoiceDate]
            .filter(Boolean)
            .join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'supplier': {
      const res = await http.get<unknown>('/oa/supplier/list', {
        params: { keyword: kw, supplierName: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.supplierId ?? r.id ?? 0),
          label: String(r.supplierName || `供应商 #${r.supplierId ?? r.id}`),
          subText: [r.supplierCode, r.categoryName].filter(Boolean).join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
    case 'product': {
      const res = await http.get<unknown>('/crm/product/list', {
        params: { keyword: kw, productName: kw, pageNum: 1, pageSize: 30 },
        silent: true,
      });
      return extractRows(res)
        .map((r) => ({
          id: Number(r.productId ?? r.id ?? 0),
          label: String(r.productName || `产品 #${r.productId ?? r.id}`),
          subText: [r.productCode, r.standardPrice != null ? `¥${r.standardPrice}` : '', r.unit]
            .filter(Boolean)
            .join(' · '),
          raw: r,
        }))
        .filter((o) => o.id > 0);
    }
  }
}

export interface BusinessEntityPickerProps {
  entityType: BusinessEntityType;
  value?: number | null;
  selectedLabel?: string;
  onChange?: (id: number | undefined, option?: BusinessEntityOption) => void;
  placeholder?: string;
  disabled?: boolean;
  clearable?: boolean;
  className?: string;
}

export function BusinessEntityPicker({
  entityType,
  value,
  selectedLabel,
  onChange,
  placeholder,
  disabled = false,
  clearable = true,
  className,
}: BusinessEntityPickerProps) {
  const [open, setOpen] = React.useState(false);
  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [cacheMap, setCacheMap] = React.useState<Map<number, BusinessEntityOption>>(() => new Map());
  const searchInputRef = React.useRef<HTMLInputElement>(null);

  React.useEffect(() => {
    if (!open) return;
    const raf = window.requestAnimationFrame(() => {
      searchInputRef.current?.focus({ preventScroll: true });
    });
    return () => window.cancelAnimationFrame(raf);
  }, [open]);

  React.useEffect(() => {
    const t = window.setTimeout(() => setKeyword(keywordInput.trim()), 250);
    return () => window.clearTimeout(t);
  }, [keywordInput]);

  const query = useQuery({
    queryKey: ['business-entity-picker', entityType, keyword],
    queryFn: () => fetchEntityOptions(entityType, keyword),
    enabled: open || Boolean(value && value > 0 && !selectedLabel),
    staleTime: 30_000,
  });

  React.useEffect(() => {
    if (!query.data?.length) return;
    setCacheMap((prev) => {
      const next = new Map(prev);
      for (const item of query.data) {
        next.set(item.id, item);
      }
      return next;
    });
  }, [query.data]);

  const currentOption = value && value > 0 ? cacheMap.get(value) : undefined;
  const displayLabel = currentOption?.label || selectedLabel || (value && value > 0 ? `#${value}` : '');
  const isMobile = useBreakpoint() === 'mobile';

  const triggerInner = (
    <>
      <span className={cn('truncate', displayLabel ? 'font-medium text-foreground' : 'text-muted-foreground')}>
        {displayLabel || placeholder || ENTITY_PLACEHOLDERS[entityType]}
      </span>
      <div className="flex shrink-0 items-center gap-1 text-muted-foreground">
        {clearable && !disabled && value && value > 0 ? (
          <span
            role="button"
            tabIndex={0}
            onClick={(e) => {
              e.stopPropagation();
              onChange?.(undefined, undefined);
            }}
            className="rounded p-0.5 hover:bg-muted hover:text-foreground"
            title="清空"
          >
            <IconX className="size-3.5" />
          </span>
        ) : null}
        <IconChevronDown className="size-3.5" />
      </div>
    </>
  );

  const listBody = (
    <>
      <div className="relative mb-2 shrink-0">
        <IconSearch className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" />
        <Input
          ref={searchInputRef}
          value={keywordInput}
          onChange={(e) => setKeywordInput(e.target.value)}
          placeholder={placeholder || ENTITY_PLACEHOLDERS[entityType]}
          className={cn('pl-8 text-xs', isMobile ? 'h-10 text-sm' : 'h-8')}
        />
      </div>

      <div className={cn('space-y-0.5 overflow-y-auto', isMobile ? 'min-h-0 flex-1' : 'max-h-60')}>
        {query.isLoading ? (
          <div className="flex items-center justify-center gap-1.5 py-6 text-xs text-muted-foreground">
            <IconLoader2 className="size-3.5 animate-spin" />
            正在检索…
          </div>
        ) : (query.data ?? []).length === 0 ? (
          <div className="py-6 text-center text-xs text-muted-foreground">暂无匹配数据</div>
        ) : (
          (query.data ?? []).map((opt) => {
            const checked = value === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                onClick={() => {
                  onChange?.(opt.id, opt);
                  setOpen(false);
                }}
                className={cn(
                  'flex w-full items-center justify-between gap-2 rounded-[8px] px-2.5 text-left transition-colors hover:bg-muted/70',
                  isMobile ? 'min-h-11 py-2 text-sm' : 'py-1.5 text-xs',
                  checked && 'bg-primary/10 text-primary',
                )}
              >
                <div className="min-w-0">
                  <div className="truncate font-medium">{opt.label}</div>
                  {opt.subText ? (
                    <div className="truncate text-[11px] text-muted-foreground">{opt.subText}</div>
                  ) : null}
                </div>
                {checked ? <IconCheck className="size-4 shrink-0 text-primary" /> : null}
              </button>
            );
          })
        )}
      </div>
    </>
  );

  if (isMobile) {
    return (
      <>
        <button
          type="button"
          disabled={disabled}
          onClick={() => setOpen(true)}
          className={cn(
            'flex min-h-10 w-full items-center justify-between gap-2 rounded-[8px] border border-input bg-background px-3 text-left text-sm transition-colors hover:border-primary/50 focus:outline-none focus:ring-2 focus:ring-ring/20 disabled:cursor-not-allowed disabled:opacity-50',
            className,
          )}
        >
          {triggerInner}
        </button>

        <Sheet open={open} onOpenChange={setOpen}>
          <SheetContent side="bottom" className="h-[82dvh] max-h-[82dvh]">
            <SheetHeader className="px-4 py-3">
              <SheetTitle>{placeholder || ENTITY_PLACEHOLDERS[entityType]}</SheetTitle>
            </SheetHeader>
            <div className="flex min-h-0 flex-1 flex-col p-4">
              {listBody}
            </div>
          </SheetContent>
        </Sheet>
      </>
    );
  }

  return (
    <Popover open={open} onOpenChange={setOpen}>
      <PopoverTrigger
        type="button"
        disabled={disabled}
        className={cn(
          'flex h-8 w-full items-center justify-between gap-2 rounded-[6px] border border-input bg-background px-2.5 text-left text-xs transition-colors hover:border-primary/50 focus:outline-none focus:ring-2 focus:ring-ring/20 disabled:cursor-not-allowed disabled:opacity-50',
          className,
        )}
      >
        {triggerInner}
      </PopoverTrigger>

      <PopoverContent align="start" className="w-[340px] p-2">
        {listBody}
      </PopoverContent>
    </Popover>
  );
}
