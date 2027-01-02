import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  IconArrowLeft,
  IconBellCheck,
  IconCheck,
  IconChevronDown,
  IconExternalLink,
  IconInbox,
  IconRefresh,
  IconSearch,
  IconSettings,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { ApprovalDrawer } from '@/components/patterns/workflow';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { Skeleton } from '@/components/ui/skeleton';
import { toast } from '@/components/ui/toast';
import {
  getInboxPage,
  getMySubscribePreferences,
  markInboxRead,
  saveMySubscribePreferences,
  type MessageInboxSummaryVO,
  type MessageSubscribeVO,
  type MyMessageVO,
} from '@/services/system/message';
import { splitRichTextParagraphs, stripHtmlToText } from '@/utils/htmlText';
import { getErrorMessage } from '@/utils/errorMessage';

export type MessageCenterTab = 'ALL' | 'UNREAD' | 'TODO' | 'ANNOUNCEMENT' | 'OTHER';

export interface OpenMessageCenterOptions {
  tab?: MessageCenterTab;
  openSubscribe?: boolean;
}

export const OPEN_MESSAGE_CENTER_EVENT = 'cloudflow:open-message-center';

export function openMessageCenterDrawer(options?: OpenMessageCenterOptions): void {
  window.dispatchEvent(new CustomEvent<OpenMessageCenterOptions>(OPEN_MESSAGE_CENTER_EVENT, { detail: options }));
}

const CATEGORY_META: Record<string, { label: string; tone: 'info' | 'warning' | 'success' | 'purple' | 'neutral' }> = {
  TODO: { label: '待办提醒', tone: 'warning' },
  CC: { label: '抄送通知', tone: 'info' },
  ANNOUNCEMENT: { label: '企业公告', tone: 'purple' },
  BIZ_REMINDER: { label: '业务提醒', tone: 'success' },
  SYSTEM: { label: '系统通知', tone: 'neutral' },
};

export interface MessageCenterDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  summary?: MessageInboxSummaryVO;
  initialTab?: MessageCenterTab;
  initialSubscribeView?: boolean;
}

export const MessageCenterDrawer: React.FC<MessageCenterDrawerProps> = ({
  open,
  onOpenChange,
  summary,
  initialTab = 'ALL',
  initialSubscribeView = false,
}) => {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [activeTab, setActiveTab] = React.useState<MessageCenterTab>(initialTab);
  const [subscribeMode, setSubscribeMode] = React.useState<boolean>(initialSubscribeView);
  const [keyword, setKeyword] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [expandedId, setExpandedId] = React.useState<number | null>(null);
  const [prefsDraft, setPrefsDraft] = React.useState<MessageSubscribeVO[]>([]);
  const [inlineApproval, setInlineApproval] = React.useState<{ instanceId?: string; taskId?: string } | null>(null);

  React.useEffect(() => {
    if (open) {
      setActiveTab(initialTab);
      setSubscribeMode(initialSubscribeView);
      setPageNum(1);
    }
  }, [open, initialTab, initialSubscribeView]);

  const queryCategory = activeTab === 'TODO' ? 'TODO' : activeTab === 'ANNOUNCEMENT' ? 'ANNOUNCEMENT' : undefined;
  const queryReadFlag = activeTab === 'UNREAD' ? 0 : undefined;
  const pageSize = 20;

  const inboxQuery = useQuery({
    queryKey: ['inbox', 'drawer-page', pageNum, pageSize, queryCategory, queryReadFlag],
    queryFn: () =>
      getInboxPage({
        pageNum,
        pageSize,
        category: queryCategory,
        readFlag: queryReadFlag,
      }),
    enabled: open && !subscribeMode,
  });

  const subscribeQuery = useQuery({
    queryKey: ['inbox', 'subscribe'],
    queryFn: getMySubscribePreferences,
    enabled: open && subscribeMode,
  });

  React.useEffect(() => {
    if (subscribeQuery.data) {
      setPrefsDraft(subscribeQuery.data);
    }
  }, [subscribeQuery.data]);

  const markReadMutation = useMutation({
    mutationFn: markInboxRead,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['inbox'] });
      await queryClient.invalidateQueries({ queryKey: ['stage0', 'workplace-overview'] });
      window.dispatchEvent(new Event('cloudflow:messages-read'));
    },
    onError: (err) => toast.error(getErrorMessage(err, '标记已读失败')),
  });

  const savePrefsMutation = useMutation({
    mutationFn: () => saveMySubscribePreferences(prefsDraft),
    onSuccess: () => {
      toast.success('消息订阅与免打扰设置已保存');
      setSubscribeMode(false);
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存订阅设置失败')),
  });

  const rawItems = inboxQuery.data?.items ?? [];
  const filteredItems = React.useMemo(() => {
    let list = rawItems;
    if (activeTab === 'OTHER') {
      list = list.filter((row) => row.messageCategory !== 'TODO' && row.messageCategory !== 'ANNOUNCEMENT');
    }
    const q = keyword.trim().toLowerCase();
    if (!q) return list;
    return list.filter((row) => {
      const title = (row.title || '').toLowerCase();
      const content = stripHtmlToText(row.content).toLowerCase();
      return title.includes(q) || content.includes(q);
    });
  }, [rawItems, activeTab, keyword]);

  const totalUnread = React.useMemo(() => {
    const summaryCount = summary?.totalUnread ?? 0;
    const pageUnread = rawItems.filter((item) => item.readFlag !== 1).length;
    return Math.max(summaryCount, pageUnread);
  }, [summary?.totalUnread, rawItems]);

  const unreadByCat = summary?.unread;
  const otherUnread = (unreadByCat?.cc ?? 0) + (unreadByCat?.bizReminder ?? 0) + (unreadByCat?.system ?? 0);

  const tryOpenApprovalLink = React.useCallback((linkUrl?: string): boolean => {
    if (!linkUrl) return false;
    const taskMatch = /^\/workflow\/task\/([^/?#]+)/.exec(linkUrl);
    if (taskMatch) {
      setInlineApproval({ taskId: decodeURIComponent(taskMatch[1]) });
      return true;
    }
    if (linkUrl.startsWith('/workflow/tasks?')) {
      const sp = new URLSearchParams(linkUrl.split('?')[1] ?? '');
      const instanceId = sp.get('instanceId') ?? undefined;
      const taskId = sp.get('taskId') ?? undefined;
      if (instanceId || taskId) {
        setInlineApproval({ instanceId, taskId });
        return true;
      }
    }
    return false;
  }, []);

  const handleToggleItem = (row: MyMessageVO) => {
    const nextExpanded = expandedId === row.recordId ? null : row.recordId;
    setExpandedId(nextExpanded);
    if (nextExpanded !== null && row.readFlag !== 1) {
      markReadMutation.mutate({ recordIds: [row.recordId] });
    }
  };

  const handleOpenBusinessLink = (row: MyMessageVO) => {
    if (!row.linkUrl) return;
    if (row.readFlag !== 1) {
      markReadMutation.mutate({ recordIds: [row.recordId] });
    }
    if (tryOpenApprovalLink(row.linkUrl)) {
      return;
    }
    if (row.linkUrl.startsWith('/')) {
      onOpenChange(false);
      navigate(row.linkUrl);
    }
  };

  const totalItems = inboxQuery.data?.total ?? 0;
  const totalPages = Math.max(1, Math.ceil(totalItems / pageSize));

  const tabItems: Array<{ id: MessageCenterTab; label: string; count?: number }> = [
    { id: 'ALL', label: '全部' },
    { id: 'UNREAD', label: '未读', count: totalUnread },
    { id: 'TODO', label: '待办', count: unreadByCat?.todo },
    { id: 'ANNOUNCEMENT', label: '公告', count: unreadByCat?.announcement },
    { id: 'OTHER', label: '业务与系统', count: otherUnread },
  ];

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" size="sm" className="w-[520px] p-0">
          <SheetHeader className="border-b border-border px-4 py-3 pr-12">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                {subscribeMode ? (
                  <Button
                    type="button"
                    size="icon-sm"
                    variant="ghost"
                    onClick={() => setSubscribeMode(false)}
                    aria-label="返回消息列表"
                  >
                    <IconArrowLeft className="size-4" stroke={1.8} />
                  </Button>
                ) : null}
                <div>
                  <div className="flex items-center gap-2">
                    <SheetTitle className="text-[15px]">
                      {subscribeMode ? '消息订阅与免打扰' : '消息与公告'}
                    </SheetTitle>
                    {!subscribeMode ? (
                      <Badge tone={totalUnread > 0 ? 'danger' : 'neutral'} className="tabular-nums">
                        {totalUnread > 0 ? `${totalUnread} 未读` : '全部已读'}
                      </Badge>
                    ) : null}
                  </div>
                  <SheetDescription className="mt-0.5 text-[11.5px]">
                    {subscribeMode
                      ? '按业务分类与触达渠道控制站内及外部推送偏好'
                      : '审批待办、企业公告与业务提醒实时汇聚于此'}
                  </SheetDescription>
                </div>
              </div>
            </div>

            {!subscribeMode ? (
              <div className="mt-2.5 flex flex-wrap items-center gap-1.5">
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  disabled={totalUnread === 0 || markReadMutation.isPending}
                  onClick={() => {
                    markReadMutation.mutate(
                      { all: true },
                      { onSuccess: () => toast.success('已全部标为已读') },
                    );
                  }}
                >
                  <IconBellCheck className="size-3.5" stroke={1.75} />
                  全部标为已读
                </Button>
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() => setSubscribeMode(true)}
                >
                  <IconSettings className="size-3.5" stroke={1.75} />
                  订阅设置
                </Button>
                <Button
                  type="button"
                  size="xs"
                  variant="ghost"
                  onClick={() => {
                    void inboxQuery.refetch();
                    void queryClient.invalidateQueries({ queryKey: ['inbox', 'summary'] });
                  }}
                >
                  <IconRefresh className="size-3.5" stroke={1.75} />
                  刷新
                </Button>
              </div>
            ) : null}
          </SheetHeader>

          {subscribeMode ? (
            <div className="flex min-h-0 flex-1 flex-col">
              <div className="flex-1 space-y-2 overflow-y-auto p-4">
                {subscribeQuery.isLoading ? (
                  <div className="space-y-2.5">
                    {Array.from({ length: 5 }).map((_, i) => (
                      <Skeleton key={i} className="h-14 w-full rounded-[8px]" />
                    ))}
                  </div>
                ) : prefsDraft.length === 0 ? (
                  <div className="rounded-[8px] border border-dashed border-border py-10 text-center text-xs text-muted-foreground">
                    当前暂无可自定义订阅项
                  </div>
                ) : (
                  prefsDraft.map((item, idx) => (
                    <div
                      key={`${item.bizModule}-${item.messageCategory}-${item.channelType}`}
                      className="flex items-center justify-between gap-3 rounded-[8px] border border-border bg-card px-3.5 py-2.5"
                    >
                      <div className="min-w-0">
                        <div className="truncate text-[13px] font-medium text-foreground">
                          {CATEGORY_META[item.messageCategory]?.label ?? item.messageCategory} · {item.channelType}
                        </div>
                        <div className="text-[11.5px] text-muted-foreground">业务模块：{item.bizModule}</div>
                      </div>
                      <Switch
                        checked={item.enabledFlag === 1}
                        onCheckedChange={(checked) => {
                          setPrefsDraft((prev) =>
                            prev.map((row, i) => (i === idx ? { ...row, enabledFlag: checked ? 1 : 0 } : row)),
                          );
                        }}
                      />
                    </div>
                  ))
                )}
              </div>
              <div className="flex items-center justify-end gap-2 border-t border-border bg-muted/30 px-4 py-3">
                <Button type="button" variant="outline" size="sm" onClick={() => setSubscribeMode(false)}>
                  返回列表
                </Button>
                <Button
                  type="button"
                  size="sm"
                  disabled={savePrefsMutation.isPending}
                  onClick={() => savePrefsMutation.mutate()}
                >
                  保存订阅设置
                </Button>
              </div>
            </div>
          ) : (
            <div className="flex min-h-0 flex-1 flex-col">
              {/* 分类过滤胶囊与即时搜索 */}
              <div className="space-y-2.5 border-b border-border/70 bg-muted/20 px-4 py-2.5">
                <div className="flex flex-wrap items-center gap-1">
                  {tabItems.map((tab) => {
                    const active = activeTab === tab.id;
                    return (
                      <button
                        key={tab.id}
                        type="button"
                        onClick={() => {
                          setActiveTab(tab.id);
                          setPageNum(1);
                          setExpandedId(null);
                        }}
                        className={cn(
                          'inline-flex h-7 cursor-pointer items-center gap-1.5 rounded-[7px] px-2.5 text-xs font-medium transition-colors',
                          active
                            ? 'bg-foreground text-background'
                            : 'text-muted-foreground hover:bg-muted hover:text-foreground',
                        )}
                      >
                        <span>{tab.label}</span>
                        {tab.count && tab.count > 0 ? (
                          <span
                            className={cn(
                              'rounded-full px-1.5 py-0 text-[10px] font-semibold tabular-nums',
                              active
                                ? 'bg-background/20 text-background'
                                : 'bg-destructive/15 text-destructive',
                            )}
                          >
                            {tab.count > 99 ? '99+' : tab.count}
                          </span>
                        ) : null}
                      </button>
                    );
                  })}
                </div>

                <div className="relative">
                  <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-slate-400" stroke={1.75} />
                  <Input
                    value={keyword}
                    onChange={(e) => setKeyword(e.target.value)}
                    placeholder="搜索当前页消息标题或正文…"
                    className="h-8 bg-card pl-8 text-xs"
                  />
                </div>
              </div>

              {/* 紧凑消息卡片流（点击就地展开，零大面积空白） */}
              <div className="flex-1 space-y-2 overflow-y-auto p-3.5">
                {inboxQuery.isLoading ? (
                  <div className="space-y-2.5">
                    {Array.from({ length: 6 }).map((_, i) => (
                      <Skeleton key={i} className="h-16 w-full rounded-[10px]" />
                    ))}
                  </div>
                ) : filteredItems.length === 0 ? (
                  <div className="flex flex-col items-center justify-center gap-1.5 py-16 text-center">
                    <IconInbox className="size-7 text-muted-foreground/70" stroke={1.5} />
                    <div className="text-[13px] font-medium text-foreground">
                      {activeTab === 'UNREAD' ? '没有未读消息' : '暂无符合条件的消息或公告'}
                    </div>
                    <div className="text-xs text-muted-foreground">
                      新的审批待办、企业公告与业务预警到达后将实时显示在这里
                    </div>
                  </div>
                ) : (
                  filteredItems.map((row) => {
                    const isUnread = row.readFlag !== 1;
                    const isExpanded = expandedId === row.recordId;
                    const meta = CATEGORY_META[row.messageCategory || ''] ?? {
                      label: row.messageCategory || '通知',
                      tone: 'neutral' as const,
                    };
                    const paragraphs = splitRichTextParagraphs(row.content);
                    const previewText = stripHtmlToText(row.content);

                    return (
                      <div
                        key={row.recordId}
                        className={cn(
                          'rounded-[10px] border transition-colors',
                          isExpanded
                            ? 'border-primary/40 bg-card shadow-sm'
                            : isUnread
                              ? 'border-border bg-card hover:border-slate-300'
                              : 'border-border/70 bg-card/70 hover:bg-card',
                        )}
                      >
                        <button
                          type="button"
                          onClick={() => handleToggleItem(row)}
                          className="flex w-full cursor-pointer items-start gap-2.5 px-3.5 py-3 text-left"
                        >
                          <span
                            className={cn(
                              'mt-1.5 size-2 shrink-0 rounded-full',
                              isUnread ? 'bg-primary' : 'bg-transparent',
                            )}
                          />
                          <div className="min-w-0 flex-1">
                            <div className="flex items-center justify-between gap-2">
                              <span
                                className={cn(
                                  'truncate text-[13px] text-foreground',
                                  isUnread ? 'font-semibold' : 'font-medium',
                                )}
                              >
                                {row.title}
                              </span>
                              <span className="shrink-0 text-[11px] text-muted-foreground tabular-nums">
                                {(row.sendTime || row.createTime || '').slice(5, 16) || '-'}
                              </span>
                            </div>

                            {!isExpanded && previewText ? (
                              <p className="mt-1 line-clamp-2 text-xs leading-relaxed text-muted-foreground">
                                {previewText}
                              </p>
                            ) : null}

                            <div className="mt-2 flex items-center justify-between gap-2">
                              <div className="flex items-center gap-1.5">
                                <Badge tone={meta.tone} className="text-[10.5px]">
                                  {meta.label}
                                </Badge>
                                {isUnread ? (
                                  <Badge tone="info" className="text-[10.5px]">
                                    未读
                                  </Badge>
                                ) : null}
                                {row.senderName ? (
                                  <span className="text-[11px] text-muted-foreground">
                                    来自 {row.senderName}
                                  </span>
                                ) : null}
                              </div>
                              <IconChevronDown
                                className={cn(
                                  'size-3.5 shrink-0 text-muted-foreground transition-transform duration-150',
                                  isExpanded && 'rotate-180 text-foreground',
                                )}
                                stroke={1.8}
                              />
                            </div>
                          </div>
                        </button>

                        {isExpanded ? (
                          <div className="border-t border-border/70 px-3.5 pb-3.5 pt-3">
                            <div className="space-y-1.5 rounded-[8px] bg-muted/40 p-3 text-[12.5px] leading-relaxed text-foreground">
                              {paragraphs.length === 0 ? (
                                <p className="text-muted-foreground">暂无详细正文内容</p>
                              ) : (
                                paragraphs.map((line, index) => (
                                  <p key={index} className="break-words">
                                    {line}
                                  </p>
                                ))
                              )}
                            </div>

                            <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                              <span className="text-[11px] text-muted-foreground tabular-nums">
                                接收时间：{row.sendTime || row.createTime || '-'}
                              </span>
                              <div className="flex items-center gap-1.5">
                                {isUnread ? (
                                  <Button
                                    type="button"
                                    size="xs"
                                    variant="outline"
                                    disabled={markReadMutation.isPending}
                                    onClick={() => markReadMutation.mutate({ recordIds: [row.recordId] })}
                                  >
                                    <IconCheck className="size-3.5" stroke={1.9} />
                                    标为已读
                                  </Button>
                                ) : null}
                                {row.linkUrl?.startsWith('/') ? (
                                  <Button
                                    type="button"
                                    size="xs"
                                    onClick={() => handleOpenBusinessLink(row)}
                                  >
                                    <IconExternalLink className="size-3.5" stroke={1.8} />
                                    前往办理
                                  </Button>
                                ) : null}
                              </div>
                            </div>
                          </div>
                        ) : null}
                      </div>
                    );
                  })
                )}
              </div>

              {totalPages > 1 ? (
                <div className="flex items-center justify-between border-t border-border bg-muted/20 px-4 py-2 text-xs text-muted-foreground">
                  <span>
                    共 {totalItems} 条 · 第 {pageNum} / {totalPages} 页
                  </span>
                  <div className="flex items-center gap-1.5">
                    <Button
                      type="button"
                      size="xs"
                      variant="outline"
                      disabled={pageNum <= 1}
                      onClick={() => {
                        setPageNum((p) => Math.max(1, p - 1));
                        setExpandedId(null);
                      }}
                    >
                      上一页
                    </Button>
                    <Button
                      type="button"
                      size="xs"
                      variant="outline"
                      disabled={pageNum >= totalPages}
                      onClick={() => {
                        setPageNum((p) => Math.min(totalPages, p + 1));
                        setExpandedId(null);
                      }}
                    >
                      下一页
                    </Button>
                  </div>
                </div>
              ) : null}
            </div>
          )}
        </SheetContent>
      </Sheet>

      <ApprovalDrawer
        open={Boolean(inlineApproval)}
        onOpenChange={(o) => !o && setInlineApproval(null)}
        instanceId={inlineApproval?.instanceId ?? null}
        taskId={inlineApproval?.taskId ?? null}
        onActionCompleted={() => {
          void inboxQuery.refetch();
          void queryClient.invalidateQueries({ queryKey: ['inbox', 'summary'] });
        }}
      />
    </>
  );
};
