import * as React from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  IconFileText,
  IconInbox,
  IconPlayerPlay,
  IconRefresh,
  IconSearch,
} from '@tabler/icons-react';
import { getLaunchCatalog, type LaunchCatalogItem } from '@/services/workflow/launch';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { FilterChips, type FilterChipOption } from '@/components/ui/filter-chips';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { TiltCard } from '@/components/ui/tilt-card';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { WorkflowLaunchDrawer } from './_components/WorkflowLaunchDrawer';

export function LaunchCatalogPage() {
  const navigate = useNavigate();
  const [categoryId, setCategoryId] = React.useState<string>('ALL');
  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [activeDefId, setActiveDefId] = React.useState<string | null>(null);

  React.useEffect(() => {
    const timer = window.setTimeout(() => setKeyword(keywordInput.trim()), 220);
    return () => window.clearTimeout(timer);
  }, [keywordInput]);

  const catalogQuery = useQuery({
    queryKey: ['workflow', 'launch-catalog', categoryId, keyword],
    queryFn: () =>
      getLaunchCatalog({
        categoryId: categoryId === 'ALL' ? undefined : Number(categoryId),
        keyword: keyword || undefined,
      }),
  });

  const categories = catalogQuery.data?.categories ?? [];
  const definitions = catalogQuery.data?.definitions ?? [];
  const totalDraftCount = catalogQuery.data?.totalDraftCount ?? 0;

  const categoryChips = React.useMemo<FilterChipOption<string>[]>(() => {
    const base: FilterChipOption<string>[] = [{ value: 'ALL', label: '全部分类' }];
    for (const c of categories) {
      base.push({ value: String(c.categoryId), label: c.categoryName });
    }
    return base;
  }, [categories]);

  const grouped = React.useMemo(() => {
    const map = new Map<string, LaunchCatalogItem[]>();
    for (const def of definitions) {
      const key = def.categoryName || def.category || '默认分类';
      const list = map.get(key) ?? [];
      list.push(def);
      map.set(key, list);
    }
    return Array.from(map.entries());
  }, [definitions]);

  return (
    <div className="flex h-full min-h-0 flex-col">
      <PageHeader
        title="发起申请大厅"
        actions={
          <>
            {totalDraftCount > 0 ? (
              <Button
                variant="outline"
                size="default"
                onClick={() => navigate('/workflow/tasks?tab=DRAFTS')}
              >
                <IconFileText className="size-3.5" stroke={1.75} />
                <span>我的草稿（{totalDraftCount}）</span>
              </Button>
            ) : null}
            <Button
              variant="outline"
              size="default"
              disabled={catalogQuery.isFetching}
              onClick={() => void catalogQuery.refetch()}
            >
              <IconRefresh
                className={catalogQuery.isFetching ? 'size-3.5 animate-spin' : 'size-3.5'}
                stroke={1.75}
              />
              <span>刷新</span>
            </Button>
          </>
        }
        filterBar={
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-64 shrink-0">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400"
                stroke={1.75}
              />
              <Input
                value={keywordInput}
                onChange={(e) => setKeywordInput(e.target.value)}
                placeholder="搜索可发起的流程名称或描述…"
                className="pl-8"
              />
            </div>
            <FilterChips
              options={categoryChips}
              value={categoryId}
              onChange={setCategoryId}
            />
          </div>
        }
      />

      <div className="min-h-0 flex-1 overflow-y-auto p-4">
        {catalogQuery.isLoading ? (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
            {Array.from({ length: 8 }).map((_, idx) => (
              <Skeleton key={idx} className="h-32 rounded-[8px]" />
            ))}
          </div>
        ) : grouped.length === 0 ? (
          <Empty className="py-20">
            <EmptyIcon>
              <IconInbox className="size-5" stroke={1.75} />
            </EmptyIcon>
            <EmptyTitle>暂无可发起的流程</EmptyTitle>
            <EmptyDescription>请联系流程管理员发布流程定义，或调整上方分类与搜索条件。</EmptyDescription>
          </Empty>
        ) : (
          <div className="space-y-6">
            {grouped.map(([groupName, items]) => (
              <div key={groupName} className="space-y-2.5">
                <div className="flex items-center gap-2">
                  <span className="text-[13px] font-semibold text-foreground">{groupName}</span>
                  <Badge tone="neutral">{items.length}</Badge>
                </div>
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4">
                  {items.map((item) => (
                    <TiltCard key={item.definitionId} maxTilt={4.5} scale={1.012}>
                      <div
                        onClick={() => item.modelValid && setActiveDefId(item.definitionId)}
                        className="group flex h-full cursor-pointer flex-col justify-between rounded-[8px] border border-border bg-card p-4 transition-colors hover:border-primary/50"
                      >
                        <div>
                          <div className="flex items-start justify-between gap-2">
                            <div className="truncate text-[14px] font-semibold text-foreground group-hover:text-primary">
                              {item.processName}
                            </div>
                            {item.version ? <Badge tone="neutral">v{item.version}</Badge> : null}
                          </div>
                          <p className="mt-1.5 line-clamp-2 text-xs text-muted-foreground">
                            {item.description || `流程编码：${item.processKey}`}
                          </p>
                        </div>

                        <div className="mt-4 flex items-center justify-between gap-2 border-t border-border/60 pt-2.5">
                          <div className="flex items-center gap-1.5">
                            {item.draftCount > 0 ? (
                              <Badge tone="warning">草稿 {item.draftCount}</Badge>
                            ) : null}
                            {!item.modelValid ? <Badge tone="danger">未就绪</Badge> : null}
                          </div>
                          <Button
                            size="xs"
                            disabled={!item.modelValid}
                            onClick={(e) => {
                              e.stopPropagation();
                              setActiveDefId(item.definitionId);
                            }}
                          >
                            <IconPlayerPlay className="size-3" stroke={2} />
                            <span>发起</span>
                          </Button>
                        </div>
                      </div>
                    </TiltCard>
                  ))}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <WorkflowLaunchDrawer
        open={activeDefId !== null}
        definitionId={activeDefId}
        onClose={() => setActiveDefId(null)}
        onSubmitted={() => navigate('/workflow/tasks?tab=INITIATED')}
      />
    </div>
  );
}

export default LaunchCatalogPage;
