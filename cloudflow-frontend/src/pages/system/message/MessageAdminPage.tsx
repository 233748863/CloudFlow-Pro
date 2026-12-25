import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconRefresh, IconSend, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Card, CardContent } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  deleteMessageChannels,
  deleteMessageTemplates,
  getMessageChannelPage,
  getMessageRecordWorkspace,
  getMessageTemplatePage,
  resendMessageRecords,
  testMessageChannel,
  type SysMessageChannelVO,
  type SysMessageRecordVO,
  type SysMessageTemplateVO,
} from '@/services/system/message';
import { getErrorMessage } from '@/utils/errorMessage';

export default function MessageAdminPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('records');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('ALL');

  const recordsQuery = useQuery({
    queryKey: ['msg-admin', 'records', pageNum, pageSize, keyword, statusFilter],
    queryFn: () =>
      getMessageRecordWorkspace({
        pageNum,
        pageSize,
        keyword: keyword.trim() || undefined,
        sendStatus: statusFilter === 'ALL' ? undefined : statusFilter,
      }),
    enabled: activeTab === 'records',
  });

  const channelsQuery = useQuery({
    queryKey: ['msg-admin', 'channels', pageNum, pageSize],
    queryFn: () => getMessageChannelPage({ pageNum, pageSize }),
    enabled: activeTab === 'channels',
  });

  const templatesQuery = useQuery({
    queryKey: ['msg-admin', 'templates', pageNum, pageSize, keyword],
    queryFn: () => getMessageTemplatePage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: activeTab === 'templates',
  });

  const resendMutation = useMutation({
    mutationFn: (recordId: number) => resendMessageRecords([recordId]),
    onSuccess: async () => {
      toast.success('已触发消息重发');
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'records'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '重发失败')),
  });

  const testChannelMutation = useMutation({
    mutationFn: (channelId: number) => testMessageChannel(channelId),
    onSuccess: (res) => toast.success(res.message || '通道测试请求已执行'),
    onError: (err) => toast.error(getErrorMessage(err, '通道测试失败')),
  });

  const deleteChannelMutation = useMutation({
    mutationFn: (channelId: number) => deleteMessageChannels([channelId]),
    onSuccess: async () => {
      toast.success('通道已删除');
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'channels'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除通道失败')),
  });

  const deleteTemplateMutation = useMutation({
    mutationFn: (templateId: number) => deleteMessageTemplates([templateId]),
    onSuccess: async () => {
      toast.success('模板已删除');
      await queryClient.invalidateQueries({ queryKey: ['msg-admin', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除模板失败')),
  });

  const stats = recordsQuery.data?.statistics;

  const recordColumns: DataTableColumn<SysMessageRecordVO>[] = [
    { key: 'title', title: '标题', render: (row) => <span className="font-medium">{row.title}</span> },
    { key: 'channelType', title: '通道', width: 90, render: (row) => <Badge tone="info">{row.channelType}</Badge> },
    { key: 'receiver', title: '接收人', render: (row) => <span>{row.receiverName || row.receiverAddrMask || '-'}</span> },
    {
      key: 'sendStatus',
      title: '投递状态',
      width: 95,
      render: (row) => (
        <Badge tone={row.sendStatus === 'SUCCESS' ? 'success' : row.sendStatus === 'FAILED' ? 'danger' : 'warning'}>
          {row.sendStatus}
        </Badge>
      ),
    },
    { key: 'sendTime', title: '发送时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.sendTime || row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 90,
      align: 'right',
      render: (row) =>
        row.sendStatus === 'FAILED' ? (
          <Button size="xs" variant="outline" disabled={resendMutation.isPending} onClick={() => resendMutation.mutate(row.recordId)}>
            <IconSend className="size-3" />
            重发
          </Button>
        ) : null,
    },
  ];

  const channelColumns: DataTableColumn<SysMessageChannelVO>[] = [
    { key: 'channelCode', title: '通道编码', render: (row) => <span className="font-mono text-xs">{row.channelCode}</span> },
    { key: 'channelName', title: '通道名称', render: (row) => <span className="font-medium">{row.channelName}</span> },
    { key: 'channelType', title: '类型', width: 95, render: (row) => <Badge tone="info">{row.channelType}</Badge> },
    { key: 'provider', title: '服务商', render: (row) => <span>{row.provider || '-'}</span> },
    {
      key: 'status',
      title: '状态',
      width: 85,
      render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '启用' : '停用'}</Badge>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 130,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => testChannelMutation.mutate(row.channelId)}>测试</Button>
          <Button size="icon-xs" variant="ghost" onClick={() => deleteChannelMutation.mutate(row.channelId)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const templateColumns: DataTableColumn<SysMessageTemplateVO>[] = [
    { key: 'templateCode', title: '模板编码', render: (row) => <span className="font-mono text-xs">{row.templateCode}</span> },
    { key: 'templateName', title: '模板名称', render: (row) => <span className="font-medium">{row.templateName}</span> },
    { key: 'channelType', title: '通道', width: 95, render: (row) => <Badge tone="info">{row.channelType}</Badge> },
    { key: 'messageCategory', title: '类别', width: 100, render: (row) => <Badge tone="purple">{row.messageCategory}</Badge> },
    { key: 'titleTemplate', title: '标题模板', render: (row) => <span className="truncate text-xs text-muted-foreground">{row.titleTemplate}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 80,
      align: 'right',
      render: (row) => (
        <Button size="icon-xs" variant="ghost" onClick={() => deleteTemplateMutation.mutate(row.templateId)}>
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="消息平台管理"
        actions={
          <Button
            size="sm"
            variant="outline"
            onClick={() => void queryClient.invalidateQueries({ queryKey: ['msg-admin'] })}
          >
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs
          value={activeTab}
          onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }}
          className="flex min-h-0 flex-1 flex-col"
        >
          <TabsList className="w-fit">
            <TabsTrigger value="records">投递记录与统计</TabsTrigger>
            <TabsTrigger value="channels">消息通道</TabsTrigger>
            <TabsTrigger value="templates">消息模板</TabsTrigger>
          </TabsList>

          <TabsContent value="records" className="flex min-h-0 flex-1 flex-col gap-3">
            <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">总投递量</div><div className="mt-0.5 text-lg font-semibold tabular-nums">{stats?.totalCount ?? 0}</div></CardContent></Card>
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">投递成功</div><div className="mt-0.5 text-lg font-semibold text-emerald-600 tabular-nums">{stats?.successCount ?? 0}</div></CardContent></Card>
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">投递失败</div><div className="mt-0.5 text-lg font-semibold text-destructive tabular-nums">{stats?.failedCount ?? 0}</div></CardContent></Card>
              <Card><CardContent className="py-2.5"><div className="text-xs text-muted-foreground">跳过 / 免打扰</div><div className="mt-0.5 text-lg font-semibold text-amber-600 tabular-nums">{stats?.skippedCount ?? 0}</div></CardContent></Card>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <Input
                value={keyword}
                onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
                placeholder="搜索标题或模板编码…"
                className="w-60"
              />
              <Select value={statusFilter} onValueChange={(v) => { setStatusFilter(v || 'ALL'); setPageNum(1); }}>
                <SelectTrigger className="w-32"><SelectValue placeholder="投递状态" /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="SUCCESS">成功</SelectItem>
                  <SelectItem value="FAILED">失败</SelectItem>
                  <SelectItem value="SKIPPED">已跳过</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <DataTablePro
              className="min-h-0 flex-1"
              columns={recordColumns}
              data={recordsQuery.data?.page.items ?? []}
              rowKey={(row) => row.recordId}
              loading={recordsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={recordsQuery.data?.page.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="channels" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={channelColumns}
              data={channelsQuery.data?.items ?? []}
              rowKey={(row) => row.channelId}
              loading={channelsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={channelsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="templates" className="flex min-h-0 flex-1 flex-col gap-2.5">
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索模板名称或编码…"
              className="w-64"
            />
            <DataTablePro
              className="min-h-0 flex-1"
              columns={templateColumns}
              data={templatesQuery.data?.items ?? []}
              rowKey={(row) => row.templateId}
              loading={templatesQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={templatesQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>
    </div>
  );
}
