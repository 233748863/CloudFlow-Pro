import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import PinyinMatch from 'pinyin-match';
import {
  IconApps,
  IconClock,
  IconFilePencil,
  IconGitBranch,
  IconHistory,
  IconStarFilled,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import {
  AppDirectory,
  type AppDirectoryCategory,
  type AppDirectoryItem,
} from '@/components/ui/app-directory';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Skeleton } from '@/components/ui/skeleton';
import { toast } from '@/components/ui/toast';
import { deleteLaunchDraft, getLaunchCatalog, toggleLaunchFavorite } from '@/services/workflow';
import type { CatalogCategoryVO, DraftBriefVO } from '@/services/workflow/types';
import {
  BUSINESS_MODULE_LABELS,
  WorkflowLaunchDrawer,
  formatDurationMs,
} from '@/components/patterns/workflow';

function mapCategories(list: CatalogCategoryVO[]): AppDirectoryCategory[] {
  return list.map((c) => ({
    id: String(c.categoryId),
    name: c.categoryName,
    count: c.processCount,
    children: c.children?.length ? mapCategories(c.children) : undefined,
  }));
}

export default function LaunchCatalogPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [activeCategoryId, setActiveCategoryId] = React.useState('ALL');
  const [keyword, setKeyword] = React.useState('');
  const [launchTarget, setLaunchTarget] = React.useState<{ definitionId: string; draftId?: string } | null>(null);
  const [deleteDraftTarget, setDeleteDraftTarget] = React.useState<DraftBriefVO | null>(null);

  const catalogQuery = useQuery({
    queryKey: ['workflow', 'launch-catalog'],
    queryFn: getLaunchCatalog,
  });

  const favMutation = useMutation({
    mutationFn: (definitionId: string) => toggleLaunchFavorite(definitionId),
    onSuccess: (favorited) => {
      toast.success(favorited ? '已添加到常用收藏' : '已取消收藏');
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'launch-catalog'] });
    },
  });

  const delDraftMutation = useMutation({
    mutationFn: (draftId: string) => deleteLaunchDraft(draftId),
    onSuccess: () => {
      toast.success('草稿已删除');
      setDeleteDraftTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'launch-catalog'] });
    },
  });

  const catalog = catalogQuery.data;

  const categories = React.useMemo<AppDirectoryCategory[]>(() => {
    const allItems = catalog?.items ?? [];
    const favCount = allItems.filter((i) => i.favorite).length;
    const recentCount = (catalog?.recentDefinitionIds ?? []).length;
    return [
      { id: 'ALL', name: '全部流程', count: allItems.length, icon: <IconApps className="size-4" /> },
      { id: 'FAV', name: '常用收藏', count: favCount, icon: <IconStarFilled className="size-4 text-amber-500" /> },
      { id: 'RECENT', name: '最近发起', count: recentCount, icon: <IconHistory className="size-4" /> },
      ...mapCategories(catalog?.categories ?? []),
    ];
  }, [catalog]);

  const filteredItems = React.useMemo<AppDirectoryItem[]>(() => {
    const all = catalog?.items ?? [];
    const recentSet = new Set(catalog?.recentDefinitionIds ?? []);
    const q = keyword.trim();

    return all
      .filter((item) => {
        if (activeCategoryId === 'FAV' && !item.favorite) return false;
        if (activeCategoryId === 'RECENT' && !recentSet.has(item.definitionId)) return false;
        if (activeCategoryId !== 'ALL' && activeCategoryId !== 'FAV' && activeCategoryId !== 'RECENT') {
          if (String(item.categoryId ?? '') !== activeCategoryId) return false;
        }
        if (!q) return true;
        const lower = q.toLowerCase();
        if (
          item.processName.toLowerCase().includes(lower) ||
          item.processKey.toLowerCase().includes(lower) ||
          (item.description?.toLowerCase().includes(lower) ?? false) ||
          (item.tags ?? []).some((t) => t.toLowerCase().includes(lower))
        ) {
          return true;
        }
        return Boolean(PinyinMatch.match(item.processName, q));
      })
      .map((item) => ({
        id: item.definitionId,
        name: item.processName,
        description: item.description || `发起 ${item.processName} 审批流程`,
        categoryId: item.categoryId ? String(item.categoryId) : undefined,
        categoryName: item.categoryName,
        badge: item.businessModule ? BUSINESS_MODULE_LABELS[item.businessModule] ?? item.businessModule : undefined,
        tags: item.tags,
        metaText: item.avgDurationMs ? `均耗 ${formatDurationMs(item.avgDurationMs)}` : '即时流转',
        favorite: item.favorite,
        icon: <IconGitBranch className="size-4" stroke={1.75} />,
      }));
  }, [activeCategoryId, catalog, keyword]);

  const recentDrafts = (catalog?.recentDrafts ?? []).slice(0, 3);

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="发起申请"
        subtitle="按业务分类快速检索流程、续填未提交草稿，发起前实时预演完整审批链路"
        actions={
          <Button type="button" variant="outline" size="sm" onClick={() => navigate('/workflow/tasks')}>
            前往审批中心
          </Button>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-4 p-4">
        {catalogQuery.isLoading ? (
        <div className="grid gap-4 lg:grid-cols-[224px_1fr]">
          <Skeleton className="h-[460px] w-full rounded-[12px]" />
          <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
            {Array.from({ length: 6 }, (_, i) => (
              <Skeleton key={i} className="h-36 w-full rounded-[12px]" />
            ))}
          </div>
        </div>
      ) : (
        <AppDirectory
          categories={categories}
          activeCategoryId={activeCategoryId}
          onSelectCategory={setActiveCategoryId}
          items={filteredItems}
          keyword={keyword}
          onKeywordChange={setKeyword}
          searchPlaceholder="搜索流程名、编码或拼音首字母（如 bx、qj）…"
          topSlot={
            recentDrafts.length > 0 ? (
              <div className="rounded-[12px] border border-border bg-card p-3">
                <div className="mb-2 flex items-center justify-between text-xs">
                  <span className="flex items-center gap-1.5 font-semibold text-foreground">
                    <IconFilePencil className="size-4 text-primary" />
                    最近未提交草稿
                  </span>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    className="h-6 px-2 text-[11px]"
                    onClick={() => navigate('/workflow/drafts')}
                  >
                    查看全部草稿
                  </Button>
                </div>
                <div className="grid gap-2 sm:grid-cols-3">
                  {recentDrafts.map((draft) => (
                    <div
                      key={draft.draftId}
                      className="flex items-center justify-between gap-2 rounded-[9px] border border-border/80 bg-muted/20 px-3 py-2"
                    >
                      <button
                        type="button"
                        onClick={() => setLaunchTarget({ definitionId: draft.definitionId, draftId: draft.draftId })}
                        className="min-w-0 flex-1 text-left"
                      >
                        <div className="truncate text-xs font-medium text-foreground">
                          {draft.title || draft.processName || '未命名草稿'}
                        </div>
                        <div className="mt-0.5 flex items-center gap-1 text-[10px] text-muted-foreground">
                          <IconClock className="size-3" />
                          <span>{draft.lastSavedAt?.slice(5, 16) ?? '-'}</span>
                        </div>
                      </button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        className="size-7 shrink-0 text-muted-foreground hover:text-destructive"
                        onClick={() => setDeleteDraftTarget(draft)}
                      >
                        <IconTrash className="size-3.5" />
                      </Button>
                    </div>
                  ))}
                </div>
              </div>
            ) : null
          }
          headerRight={
            <Badge tone="neutral" className="h-7 px-2.5 text-xs">
              共 {filteredItems.length} 个可发起流程
            </Badge>
          }
          onItemClick={(item) => setLaunchTarget({ definitionId: item.id })}
          onToggleFavorite={(item) => favMutation.mutate(item.id)}
        />
      )}
      </div>

      <WorkflowLaunchDrawer
        open={Boolean(launchTarget)}
        onOpenChange={(o) => !o && setLaunchTarget(null)}
        definitionId={launchTarget?.definitionId ?? null}
        draftId={launchTarget?.draftId ?? null}
        onSubmitted={() => navigate('/my-apps')}
      />

      <ConfirmAlertDialog
        open={Boolean(deleteDraftTarget)}
        onOpenChange={(o) => !o && setDeleteDraftTarget(null)}
        title="删除未提交草稿"
        description={`确定删除草稿「${deleteDraftTarget?.title || deleteDraftTarget?.processName || ''}」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={delDraftMutation.isPending}
        onConfirm={() => {
          if (deleteDraftTarget) delDraftMutation.mutate(deleteDraftTarget.draftId);
        }}
      />
    </div>
  );
}
