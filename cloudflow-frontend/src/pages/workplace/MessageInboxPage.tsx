import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  IconBellCheck,
  IconExternalLink,
  IconRefresh,
  IconSearch,
  IconSettings,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { ApprovalDrawer } from '@/components/patterns/workflow';
import { CalmInbox, type CalmInboxItem } from '@/components/ui/calm-inbox';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  getInboxPage,
  getInboxSummary,
  getMySubscribePreferences,
  markInboxRead,
  saveMySubscribePreferences,
  type MessageSubscribeVO,
  type MyMessageVO,
} from '@/services/system/message';
import { getErrorMessage } from '@/utils/errorMessage';
import { splitRichTextParagraphs, stripHtmlToText } from '@/utils/htmlText';

const CATEGORY_MAP: Record<string, { label: string; tone: 'info' | 'warning' | 'success' | 'purple' | 'neutral' }> = {
  TODO: { label: '待办提醒', tone: 'warning' },
  CC: { label: '抄送通知', tone: 'info' },
  ANNOUNCEMENT: { label: '企业公告', tone: 'purple' },
  BIZ_REMINDER: { label: '业务提醒', tone: 'success' },
  SYSTEM: { label: '系统通知', tone: 'neutral' },
};

export default function MessageInboxPage({
  defaultCategory = 'ALL',
  defaultOpenSubscribe = false,
}: {
  defaultCategory?: string;
  defaultOpenSubscribe?: boolean;
} = {}) {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [category, setCategory] = React.useState(defaultCategory);
  const [readFilter, setReadFilter] = React.useState('ALL');
  const [viewMode, setViewMode] = React.useState<'inbox' | 'table'>('inbox');
  const [keyword, setKeyword] = React.useState('');
  const [selected, setSelected] = React.useState<MyMessageVO | null>(null);
  const [inlineApproval, setInlineApproval] = React.useState<{ instanceId?: string; taskId?: string } | null>(null);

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
  const [prefOpen, setPrefOpen] = React.useState(defaultOpenSubscribe);
  const [prefsDraft, setPrefsDraft] = React.useState<MessageSubscribeVO[]>([]);

  React.useEffect(() => {
    setCategory(defaultCategory);
    setPageNum(1);
  }, [defaultCategory]);

  React.useEffect(() => {
    setPrefOpen(defaultOpenSubscribe);
  }, [defaultOpenSubscribe]);

  const summaryQuery = useQuery({
    queryKey: ['inbox', 'summary'],
    queryFn: () => getInboxSummary(5),
  });

  const inboxQuery = useQuery({
    queryKey: ['inbox', 'page', pageNum, pageSize, category, readFilter, keyword],
    queryFn: () =>
      getInboxPage({
        pageNum,
        pageSize,
        category: category === 'ALL' ? undefined : category,
        readFlag: readFilter === 'ALL' ? undefined : Number(readFilter),
        keyword: keyword.trim() || undefined,
      }),
  });

  const subscribeQuery = useQuery({
    queryKey: ['inbox', 'subscribe'],
    queryFn: getMySubscribePreferences,
    enabled: prefOpen,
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
      window.dispatchEvent(new Event('cloudflow:messages-read'));
    },
    onError: (err) => toast.error(getErrorMessage(err, '标记已读失败')),
  });

  const savePrefsMutation = useMutation({
    mutationFn: () => saveMySubscribePreferences(prefsDraft),
    onSuccess: () => {
      toast.success('消息订阅与免打扰设置已保存');
      setPrefOpen(false);
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存订阅设置失败')),
  });

  const handleOpenDetail = (row: MyMessageVO) => {
    setSelected(row);
    if (row.readFlag !== 1) {
      markReadMutation.mutate({ recordIds: [row.recordId] });
    }
  };

  const columns: DataTableColumn<MyMessageVO>[] = [
    {
      key: 'readFlag',
      title: '状态',
      width: 82,
      render: (row) => (
        <Badge tone={row.readFlag === 1 ? 'neutral' : 'info'} dot={row.readFlag !== 1}>
          {row.readFlag === 1 ? '已读' : '未读'}
        </Badge>
      ),
    },
    {
      key: 'messageCategory',
      title: '分类',
      width: 110,
      render: (row) => {
        const meta = CATEGORY_MAP[row.messageCategory || ''] ?? { label: row.messageCategory || '通知', tone: 'neutral' as const };
        return <Badge tone={meta.tone}>{meta.label}</Badge>;
      },
    },
    {
      key: 'title',
      title: '消息标题与摘要',
      render: (row) => (
        <div className="min-w-0">
          <div className={row.readFlag === 1 ? 'truncate text-foreground' : 'truncate font-semibold text-foreground'}>
            {row.title}
          </div>
          {row.content ? (
            <div className="truncate text-xs text-muted-foreground">{stripHtmlToText(row.content)}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'sendTime',
      title: '接收时间',
      width: 170,
      render: (row) => <span className="text-muted-foreground">{row.sendTime || row.createTime || '-'}</span>,
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="消息与公告中心"
        badge={
          <Badge tone={(summaryQuery.data?.totalUnread ?? 0) > 0 ? 'danger' : 'neutral'}>
            未读 {summaryQuery.data?.totalUnread ?? 0}
          </Badge>
        }
        actions={
          <>
            <SegmentedControl<'inbox' | 'table'>
              size="sm"
              value={viewMode}
              onChange={setViewMode}
              options={[
                { value: 'inbox', label: '双栏收件箱' },
                { value: 'table', label: '台账表格' },
              ]}
            />
            <Button
              size="sm"
              variant="outline"
              disabled={(summaryQuery.data?.totalUnread ?? 0) === 0 || markReadMutation.isPending}
              onClick={() => {
                markReadMutation.mutate({ all: true }, { onSuccess: () => toast.success('已全部标为已读') });
              }}
            >
              <IconBellCheck className="size-3.5" stroke={1.75} />
              全部标为已读
            </Button>
            <Button size="sm" variant="outline" onClick={() => setPrefOpen(true)}>
              <IconSettings className="size-3.5" stroke={1.75} />
              订阅与免打扰
            </Button>
            <Button size="sm" variant="outline" onClick={() => void inboxQuery.refetch()}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
          </>
        }
        filterBar={
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-64">
              <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-slate-400" stroke={1.75} />
              <Input
                value={keyword}
                onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
                placeholder="搜索消息标题或内容…"
                className="pl-8"
              />
            </div>
            <Select value={category} onValueChange={(v) => { setCategory(v || 'ALL'); setPageNum(1); }}>
              <SelectTrigger className="w-36"><SelectValue placeholder="全部分类" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部分类</SelectItem>
                <SelectItem value="TODO">待办提醒</SelectItem>
                <SelectItem value="CC">抄送通知</SelectItem>
                <SelectItem value="ANNOUNCEMENT">企业公告</SelectItem>
                <SelectItem value="BIZ_REMINDER">业务提醒</SelectItem>
                <SelectItem value="SYSTEM">系统通知</SelectItem>
              </SelectContent>
            </Select>
            <Select value={readFilter} onValueChange={(v) => { setReadFilter(v || 'ALL'); setPageNum(1); }}>
              <SelectTrigger className="w-28"><SelectValue placeholder="阅读状态" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部状态</SelectItem>
                <SelectItem value="0">仅未读</SelectItem>
                <SelectItem value="1">仅已读</SelectItem>
              </SelectContent>
            </Select>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        {viewMode === 'inbox' ? (
          <CalmInbox
            loading={inboxQuery.isLoading}
            selectedId={selected ? String(selected.recordId) : null}
            items={(inboxQuery.data?.items ?? []).map<CalmInboxItem>((row) => ({
              id: String(row.recordId),
              title: row.title,
              content: row.content,
              categoryLabel: CATEGORY_MAP[row.messageCategory || '']?.label ?? row.messageCategory ?? '通知',
              unread: row.readFlag !== 1,
              time: row.sendTime || row.createTime,
              linkUrl: row.linkUrl,
              payload: row,
            }))}
            onSelect={(item) => {
              const row = item.payload as MyMessageVO | undefined;
              if (row) handleOpenDetail(row);
            }}
            onMarkRead={(item) => {
              const row = item.payload as MyMessageVO | undefined;
              if (row && row.readFlag !== 1) markReadMutation.mutate({ recordIds: [row.recordId] });
            }}
            onOpenLink={(item) => {
              if (tryOpenApprovalLink(item.linkUrl)) return;
              if (item.linkUrl?.startsWith('/')) navigate(item.linkUrl);
            }}
          />
        ) : (
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={inboxQuery.data?.items ?? []}
            rowKey={(row) => row.recordId}
            loading={inboxQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={inboxQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            onRowClick={handleOpenDetail}
            activeRowKey={selected?.recordId}
            emptyTitle="暂无站内消息"
            emptyDescription="审批待办、企业公告与系统提醒将统一汇聚于此"
          />
        )}
      </div>

      <DetailDrawer
        open={viewMode === 'table' && Boolean(selected)}
        onOpenChange={(open) => { if (!open) setSelected(null); }}
        title={selected?.title || '消息详情'}
        description={selected?.sendTime || selected?.createTime}
        size="md"
        footer={
          selected?.linkUrl?.startsWith('/') ? (
            <Button
              size="sm"
              onClick={() => {
                const target = selected.linkUrl!;
                setSelected(null);
                if (!tryOpenApprovalLink(target)) {
                  navigate(target);
                }
              }}
            >
              <IconExternalLink className="size-3.5" stroke={1.75} />
              前往关联单据
            </Button>
          ) : undefined
        }
      >
        <div className="space-y-3">
          <div className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
            <Badge tone={CATEGORY_MAP[selected?.messageCategory || '']?.tone ?? 'neutral'}>
              {CATEGORY_MAP[selected?.messageCategory || '']?.label ?? selected?.messageCategory ?? '通知'}
            </Badge>
            {selected?.senderName ? <span>发送人：{selected.senderName}</span> : null}
          </div>
          <div className="space-y-2 rounded-[6px] border border-border bg-muted/40 p-3.5 text-[13px] leading-relaxed text-foreground">
            {(() => {
              const paragraphs = splitRichTextParagraphs(selected?.content);
              if (paragraphs.length === 0) {
                return <p className="text-muted-foreground">暂无正文内容</p>;
              }
              return paragraphs.map((line, index) => (
                <p key={index} className="break-words">
                  {line}
                </p>
              ));
            })()}
          </div>
        </div>
      </DetailDrawer>

      <DetailDrawer
        open={prefOpen}
        onOpenChange={setPrefOpen}
        title="消息订阅与免打扰偏好"
        description="按业务类别与触达渠道自定义是否接收推送"
        size="md"
        footer={
          <>
            <Button variant="outline" size="sm" onClick={() => setPrefOpen(false)}>取消</Button>
            <Button size="sm" disabled={savePrefsMutation.isPending} onClick={() => savePrefsMutation.mutate()}>
              保存设置
            </Button>
          </>
        }
      >
        <div className="space-y-2.5">
          {prefsDraft.length === 0 ? (
            <div className="rounded-[6px] border border-dashed border-border py-8 text-center text-xs text-muted-foreground">
              当前暂无可自定义订阅项
            </div>
          ) : (
            prefsDraft.map((item, idx) => (
              <div
                key={`${item.bizModule}-${item.messageCategory}-${item.channelType}`}
                className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2.5"
              >
                <div>
                  <div className="text-[13px] font-medium text-foreground">
                    {CATEGORY_MAP[item.messageCategory]?.label ?? item.messageCategory} · {item.channelType}
                  </div>
                  <div className="text-xs text-muted-foreground">模块：{item.bizModule}</div>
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
      </DetailDrawer>

      <ApprovalDrawer
        open={Boolean(inlineApproval)}
        onOpenChange={(o) => !o && setInlineApproval(null)}
        instanceId={inlineApproval?.instanceId ?? null}
        taskId={inlineApproval?.taskId ?? null}
        onActionCompleted={() => void inboxQuery.refetch()}
      />
    </div>
  );
}
