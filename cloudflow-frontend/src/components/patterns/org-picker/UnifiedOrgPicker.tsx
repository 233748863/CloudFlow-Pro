import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  IconBuilding,
  IconCheck,
  IconChevronDown,
  IconLoader2,
  IconSearch,
  IconUser,
  IconX,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { cn } from '@/lib/utils';
import { http } from '@/services/http';

export type OrgPickerMode = 'user' | 'employee' | 'dept' | 'role';

export interface OrgOptionItem {
  id: number;
  name: string;
  subText?: string;
  deptId?: number;
  deptName?: string;
}

interface RawUserOption {
  userId?: number;
  id?: number;
  nickName?: string;
  userName?: string;
  deptId?: number;
  deptName?: string;
}

interface RawEmployeeOption {
  id?: number;
  employeeId?: number;
  name?: string;
  empNo?: string;
  deptId?: number;
  deptName?: string;
  positionName?: string;
}

interface RawDeptNode {
  deptId: number;
  deptName: string;
  children?: RawDeptNode[];
}

interface RawRoleOption {
  roleId?: number;
  id?: number;
  roleName?: string;
  roleKey?: string;
}

function flattenDepts(nodes: RawDeptNode[], depth = 0): OrgOptionItem[] {
  const result: OrgOptionItem[] = [];
  for (const n of nodes) {
    result.push({
      id: n.deptId,
      name: n.deptName,
      subText: depth > 0 ? `${'─ '.repeat(Math.min(depth, 3))}子部门` : '顶级部门',
      deptId: n.deptId,
      deptName: n.deptName,
    });
    if (Array.isArray(n.children) && n.children.length > 0) {
      result.push(...flattenDepts(n.children, depth + 1));
    }
  }
  return result;
}

function extractItems<T>(res: unknown): T[] {
  if (Array.isArray(res)) return res as T[];
  if (res && typeof res === 'object') {
    const rec = res as Record<string, unknown>;
    if (Array.isArray(rec.items)) return rec.items as T[];
    if (Array.isArray(rec.records)) return rec.records as T[];
    if (Array.isArray(rec.rows)) return rec.rows as T[];
    if (Array.isArray(rec.list)) return rec.list as T[];
  }
  return [];
}

export interface UnifiedOrgPickerProps {
  mode?: OrgPickerMode;
  multiple?: boolean;
  /** 单选时传 number | null | undefined，多选时传 number[] */
  value?: number | number[] | null;
  /** 已知显示名称（编辑回显时避免空白） */
  selectedLabel?: string;
  /** 已知多选回显项（编辑回显时立即展示真实姓名） */
  initialSelectedItems?: OrgOptionItem[];
  onChange?: (value: number | number[] | undefined, items: OrgOptionItem[]) => void;
  placeholder?: string;
  disabled?: boolean;
  clearable?: boolean;
  className?: string;
}

export function UnifiedOrgPicker({
  mode = 'user',
  multiple = false,
  value,
  selectedLabel,
  initialSelectedItems,
  onChange,
  placeholder,
  disabled = false,
  clearable = true,
  className,
}: UnifiedOrgPickerProps) {
  const [open, setOpen] = React.useState(false);
  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const isMobile = useBreakpoint() === 'mobile';
  const [cacheMap, setCacheMap] = React.useState<Map<number, OrgOptionItem>>(() => new Map());
  const searchInputRef = React.useRef<HTMLInputElement>(null);

  React.useEffect(() => {
    if (!open) return;
    const raf = window.requestAnimationFrame(() => {
      searchInputRef.current?.focus({ preventScroll: true });
    });
    return () => window.cancelAnimationFrame(raf);
  }, [open]);

  React.useEffect(() => {
    if (!initialSelectedItems || initialSelectedItems.length === 0) return;
    setCacheMap((prev) => {
      const next = new Map(prev);
      for (const item of initialSelectedItems) {
        if (item.id > 0 && item.name && !next.has(item.id)) {
          next.set(item.id, item);
        }
      }
      return next;
    });
  }, [initialSelectedItems]);

  React.useEffect(() => {
    const t = window.setTimeout(() => setKeyword(keywordInput.trim()), 200);
    return () => window.clearTimeout(t);
  }, [keywordInput]);

  const selectedIds = React.useMemo<number[]>(() => {
    if (Array.isArray(value)) return value.filter((id) => Number.isFinite(id) && id > 0);
    if (typeof value === 'number' && Number.isFinite(value) && value > 0) return [value];
    return [];
  }, [value]);

  const optionsQuery = useQuery({
    queryKey: ['unified-org-picker', mode, keyword],
    queryFn: async (): Promise<OrgOptionItem[]> => {
      if (mode === 'role') {
        const res = await http.get<unknown>('/auth/system/role/optionselect', {
          silent: true,
        });
        const list = extractItems<RawRoleOption>(res)
          .map((r) => ({
            id: Number(r.roleId ?? r.id ?? 0),
            name: r.roleName || r.roleKey || `角色 #${r.roleId ?? r.id}`,
            subText: r.roleKey,
          }))
          .filter((r) => r.id > 0);
        if (!keyword) return list;
        const lower = keyword.toLowerCase();
        return list.filter(
          (r) =>
            r.name.toLowerCase().includes(lower) ||
            (r.subText && r.subText.toLowerCase().includes(lower)),
        );
      }
      if (mode === 'dept') {
        const res = await http.get<RawDeptNode[]>('/auth/system/dept/tree', {
          params: keyword ? { deptName: keyword } : undefined,
          silent: true,
        });
        const list = flattenDepts(Array.isArray(res) ? res : []);
        if (!keyword) return list;
        const lower = keyword.toLowerCase();
        return list.filter((i) => i.name.toLowerCase().includes(lower));
      }
      if (mode === 'employee') {
        const res = await http.get<unknown>('/hr/employees', {
          params: { keyword: keyword || undefined, pageNum: 1, pageSize: 50 },
          silent: true,
        });
        return extractItems<RawEmployeeOption>(res)
          .map((e) => ({
            id: Number(e.id ?? e.employeeId ?? 0),
            name: e.name || `员工 #${e.id ?? e.employeeId}`,
            subText: [e.empNo, e.deptName, e.positionName].filter(Boolean).join(' · '),
            deptId: e.deptId,
            deptName: e.deptName,
          }))
          .filter((e) => e.id > 0);
      }
      // 默认 mode === 'user'
      const res = await http.get<unknown>('/auth/system/user/options', {
        params: { keyword: keyword || undefined, pageNum: 1, pageSize: 100 },
        silent: true,
      });
      const list = extractItems<RawUserOption>(res)
        .map((u) => ({
          id: Number(u.userId ?? u.id ?? 0),
          name: u.nickName || u.userName || `用户 #${u.userId ?? u.id}`,
          subText: [u.userName, u.deptName].filter(Boolean).join(' · '),
          deptId: u.deptId,
          deptName: u.deptName,
        }))
        .filter((u) => u.id > 0);
      if (!keyword) return list;
      const lower = keyword.toLowerCase();
      return list.filter(
        (u) =>
          u.name.toLowerCase().includes(lower) ||
          (u.subText && u.subText.toLowerCase().includes(lower)),
      );
    },
    enabled: open || selectedIds.length > 0,
    staleTime: 60_000,
  });

  React.useEffect(() => {
    const items = optionsQuery.data;
    if (!items || items.length === 0) return;
    setCacheMap((prev) => {
      const next = new Map(prev);
      for (const item of items) {
        next.set(item.id, item);
      }
      return next;
    });
  }, [optionsQuery.data]);

  const resolvedSelected = React.useMemo<OrgOptionItem[]>(() => {
    return selectedIds.map((id) => {
      const cached = cacheMap.get(id);
      if (cached) return cached;
      return {
        id,
        name: !multiple && selectedLabel ? selectedLabel : `#${id}`,
      };
    });
  }, [cacheMap, multiple, selectedIds, selectedLabel]);

  const toggleItem = (item: OrgOptionItem) => {
    if (!multiple) {
      onChange?.(item.id, [item]);
      setOpen(false);
      return;
    }
    const exists = selectedIds.includes(item.id);
    const nextIds = exists ? selectedIds.filter((i) => i !== item.id) : [...selectedIds, item.id];
    const nextItems = nextIds.map(
      (id) => (id === item.id ? item : cacheMap.get(id) ?? { id, name: `#${id}` }),
    );
    onChange?.(nextIds, nextItems);
  };

  const handleClear = (e: React.MouseEvent) => {
    e.stopPropagation();
    onChange?.(multiple ? [] : undefined, []);
  };

  const defaultPlaceholder =
    placeholder ??
    (mode === 'dept'
      ? '选择部门…'
      : mode === 'role'
        ? '搜索并选择角色…'
        : mode === 'employee'
          ? '搜索并选择员工档案…'
          : '搜索并选择人员…');

  const triggerContent = (
    <>
      <div className="flex min-w-0 flex-1 flex-wrap items-center gap-1">
        {resolvedSelected.length === 0 ? (
          <span className="truncate text-muted-foreground">{defaultPlaceholder}</span>
        ) : multiple ? (
          resolvedSelected.map((item) => (
            <Badge key={item.id} tone="info" className="gap-1 pr-1">
              <span className="max-w-[120px] truncate">{item.name}</span>
              {!disabled ? (
                <span
                  role="button"
                  tabIndex={0}
                  onClick={(e) => {
                    e.stopPropagation();
                    toggleItem(item);
                  }}
                  className="cursor-pointer rounded-full p-0.5 hover:bg-primary/20"
                >
                  <IconX className="size-2.5" />
                </span>
              ) : null}
            </Badge>
          ))
        ) : (
          <span className="flex min-w-0 items-center gap-1.5 truncate text-foreground">
            {mode === 'dept' ? (
              <IconBuilding className="size-3.5 shrink-0 text-muted-foreground" />
            ) : (
              <IconUser className="size-3.5 shrink-0 text-muted-foreground" />
            )}
            <span className="truncate font-medium">{resolvedSelected[0].name}</span>
            {resolvedSelected[0].deptName && mode !== 'dept' ? (
              <span className="truncate text-[11px] text-muted-foreground">
                ({resolvedSelected[0].deptName})
              </span>
            ) : null}
          </span>
        )}
      </div>
      <div className="flex shrink-0 items-center gap-1 text-muted-foreground">
        {clearable && !disabled && resolvedSelected.length > 0 ? (
          <span
            role="button"
            tabIndex={0}
            onClick={handleClear}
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

  const pickerBody = (
    <>
      <div className="relative mb-2 shrink-0">
        <IconSearch className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" />
        <Input
          ref={searchInputRef}
          value={keywordInput}
          onChange={(e) => setKeywordInput(e.target.value)}
          placeholder={mode === 'dept' ? '输入部门名称搜索…' : '输入姓名 / 账号 / 部门搜索…'}
          className={cn('pl-8 text-xs', isMobile ? 'h-10 text-sm' : 'h-8')}
        />
      </div>

      <div className={cn('space-y-0.5 overflow-y-auto', isMobile ? 'min-h-0 flex-1' : 'max-h-60')}>
        {optionsQuery.isLoading ? (
          <div className="flex items-center justify-center gap-1.5 py-6 text-xs text-muted-foreground">
            <IconLoader2 className="size-3.5 animate-spin" />
            正在加载候选列表…
          </div>
        ) : (optionsQuery.data ?? []).length === 0 ? (
          <div className="py-6 text-center text-xs text-muted-foreground">未匹配到相关人员或部门</div>
        ) : (
          (optionsQuery.data ?? []).map((item) => {
            const checked = selectedIds.includes(item.id);
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => toggleItem(item)}
                className={cn(
                  'flex w-full items-center justify-between gap-2 rounded-[8px] px-2.5 text-left transition-colors hover:bg-muted/70',
                  isMobile ? 'min-h-11 py-2 text-sm' : 'py-1.5 text-xs',
                  checked && 'bg-primary/10 text-primary',
                )}
              >
                <div className="min-w-0">
                  <div className="truncate font-medium">{item.name}</div>
                  {item.subText ? (
                    <div className="truncate text-[11px] text-muted-foreground">{item.subText}</div>
                  ) : null}
                </div>
                {checked ? <IconCheck className="size-4 shrink-0 text-primary" /> : null}
              </button>
            );
          })
        )}
      </div>

      {multiple && (selectedIds.length > 0 || isMobile) ? (
        <div className="mt-2 flex shrink-0 items-center justify-between border-t border-border pt-2.5">
          <span className="text-xs text-muted-foreground">已选 {selectedIds.length} 项</span>
          <Button type="button" size={isMobile ? 'sm' : 'xs'} className={isMobile ? 'min-h-10 px-5' : undefined} onClick={() => setOpen(false)}>
            确定
          </Button>
        </div>
      ) : null}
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
            'flex min-h-10 w-full items-center justify-between gap-2 rounded-[8px] border border-input bg-background px-3 py-1.5 text-left text-sm transition-colors hover:border-primary/50 focus:outline-none focus:ring-2 focus:ring-ring/20 disabled:cursor-not-allowed disabled:opacity-50',
            className,
          )}
        >
          {triggerContent}
        </button>

        <Sheet open={open} onOpenChange={setOpen}>
          <SheetContent side="bottom" className="h-[82dvh] max-h-[82dvh]">
            <SheetHeader className="px-4 py-3">
              <SheetTitle>{defaultPlaceholder}</SheetTitle>
            </SheetHeader>
            <div className="flex min-h-0 flex-1 flex-col p-4">
              {pickerBody}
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
          'flex min-h-8 w-full items-center justify-between gap-2 rounded-[6px] border border-input bg-background px-2.5 py-1 text-left text-xs transition-colors hover:border-primary/50 focus:outline-none focus:ring-2 focus:ring-ring/20 disabled:cursor-not-allowed disabled:opacity-50',
          className,
        )}
      >
        {triggerContent}
      </PopoverTrigger>

      <PopoverContent align="start" className="w-[320px] p-2">
        {pickerBody}
      </PopoverContent>
    </Popover>
  );
}
