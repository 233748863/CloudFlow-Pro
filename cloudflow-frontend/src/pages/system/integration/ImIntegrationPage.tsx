import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBell,
  IconBrandDingtalk,
  IconBrandWechat,
  IconCheckbox,
  IconMessage2,
  IconPlugConnected,
  IconRefresh,
  IconUsersGroup,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { IntegrationBeam } from '@/components/ui/integration-beam';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  getImBindingPage,
  getImConfigOverview,
  getImSyncList,
  testImConfig,
  type ImBindingEntryVO,
  type ImConfigVO,
  type ImSyncRunVO,
} from '@/services/system/integration';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, IM_PLATFORM_LABELS, labelOf } from '@/lib/enum-labels';

export default function ImIntegrationPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('config');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [bindingKeyword, setBindingKeyword] = React.useState('');

  const configQuery = useQuery({
    queryKey: ['integration', 'im-config', pageNum, pageSize],
    queryFn: () => getImConfigOverview({ pageNum, pageSize }),
  });

  const configs = configQuery.data?.page?.items ?? configQuery.data?.items ?? configQuery.data?.records ?? [];
  const firstConfigId = configs[0]?.configId;

  const syncQuery = useQuery({
    queryKey: ['integration', 'im-sync', firstConfigId, pageNum, pageSize],
    queryFn: () => getImSyncList({ configId: firstConfigId!, pageNum, pageSize }),
    enabled: activeTab === 'sync' && Boolean(firstConfigId),
  });

  const bindingQuery = useQuery({
    queryKey: ['integration', 'im-bindings', pageNum, pageSize, bindingKeyword],
    queryFn: () => getImBindingPage({ pageNum, pageSize, keyword: bindingKeyword.trim() || undefined }),
    enabled: activeTab === 'bindings',
  });

  const testMutation = useMutation({
    mutationFn: (row: ImConfigVO) => testImConfig(row.configId, row.version ?? 0),
    onSuccess: (res) => toast.success(res.message || 'IM 连通性检测通过'),
    onError: (err) => toast.error(getErrorMessage(err, '连通性测试失败')),
  });

  const configColumns: DataTableColumn<ImConfigVO>[] = [
    { key: 'platform', title: '平台', width: 100, render: (row) => <Badge tone="info">{labelOf(row.platform, IM_PLATFORM_LABELS)}</Badge> },
    { key: 'configName', title: '配置名称', render: (row) => <span className="font-medium">{row.configName || row.corpId || '-'}</span> },
    { key: 'corpId', title: '企业标识', render: (row) => <span className="font-mono text-xs">{row.corpId || '-'}</span> },
    { key: 'agentId', title: '应用标识', render: (row) => <span className="font-mono text-xs">{row.agentId || '-'}</span> },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => <Badge tone={row.enabled ? 'success' : 'neutral'}>{row.enabled ? '启用' : '停用'}</Badge>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <Button size="xs" variant="outline" disabled={testMutation.isPending} onClick={() => testMutation.mutate(row)}>
          <IconPlugConnected className="size-3.5" />
          测试
        </Button>
      ),
    },
  ];

  const syncColumns: DataTableColumn<ImSyncRunVO>[] = [
    { key: 'syncRunId', title: '批次号', width: 90, render: (row) => <span className="font-mono text-xs">#{row.syncRunId}</span> },
    { key: 'status', title: '状态', width: 110, render: (row) => <Badge tone={row.status === 'COMPLETED' ? 'success' : 'info'}>{labelOf(row.status, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'counts', title: '新增 / 更新 / 跳过', render: (row) => <span className="tabular-nums text-xs">{row.createdCount ?? 0} / {row.updatedCount ?? 0} / {row.skippedCount ?? 0}</span> },
    { key: 'createTime', title: '执行时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
  ];

  const bindingColumns: DataTableColumn<ImBindingEntryVO>[] = [
    { key: 'userName', title: '内部账号', render: (row) => <span className="font-medium">{row.nickName || row.userName || row.userId}</span> },
    { key: 'platform', title: '平台', width: 95, render: (row) => <Badge tone="info">{labelOf(row.platform, IM_PLATFORM_LABELS)}</Badge> },
    { key: 'externalUserId', title: '外部成员标识', render: (row) => <span className="font-mono text-xs">{row.externalUserId}</span> },
    { key: 'status', title: '状态', width: 90, render: (row) => <Badge tone={row.status === 'BOUND' || row.status === 'ACTIVE' ? 'success' : 'neutral'}>{labelOf(row.status, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'bindTime', title: '绑定时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.bindTime || '-'}</span> },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="企业 IM 集成中心"
        actions={
          <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['integration'] })}>
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <div className="shrink-0 rounded-[18px] bg-[#F0F0F0] p-1.5 dark:bg-[#161618]">
          <div className="grid grid-cols-1 items-center gap-4 rounded-[14px] border border-[#E5E5E5] bg-card px-5 py-4 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E] lg:grid-cols-12">
            <div className="space-y-1 lg:col-span-4">
              <div className="text-[13px] font-semibold text-foreground">企业协作生态实时脉冲中枢</div>
              <p className="text-xs leading-relaxed text-muted-foreground">
                点击任意通道图标可临时暂停或恢复实时同步流光，悬停查看当前连通渠道状态。
              </p>
            </div>
            <div className="lg:col-span-8">
              <IntegrationBeam
                center={{ name: 'CloudFlow 协同中枢' }}
                left={[
                  { name: '企业微信', subtitle: '组织与消息', logo: <IconBrandWechat className="size-5 text-emerald-600" stroke={1.8} /> },
                  { name: '钉钉工作台', subtitle: '待办回执', logo: <IconBrandDingtalk className="size-5 text-blue-600" stroke={1.8} /> },
                  { name: '飞书协作', subtitle: '卡片通知', logo: <IconMessage2 className="size-5 text-sky-600" stroke={1.8} /> },
                ]}
                right={[
                  { name: '审批待办中心', subtitle: '实时推送', logo: <IconCheckbox className="size-5 text-foreground" stroke={1.8} /> },
                  { name: '组织通讯录', subtitle: '自动同步', logo: <IconUsersGroup className="size-5 text-foreground" stroke={1.8} /> },
                  { name: '站内消息流', subtitle: '多端触达', logo: <IconBell className="size-5 text-foreground" stroke={1.8} /> },
                ]}
              />
            </div>
          </div>
        </div>

        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="config">渠道配置</TabsTrigger>
            <TabsTrigger value="sync">通讯录同步记录</TabsTrigger>
            <TabsTrigger value="bindings">成员绑定关系</TabsTrigger>
          </TabsList>

          <TabsContent value="config" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={configColumns}
              data={configs}
              rowKey={(row) => row.configId}
              loading={configQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="sync" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={syncColumns}
              data={syncQuery.data?.items ?? []}
              rowKey={(row) => row.syncRunId}
              loading={syncQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={syncQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="bindings" className="flex min-h-0 flex-1 flex-col gap-2.5">
            <Input
              value={bindingKeyword}
              onChange={(e) => { setBindingKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索成员姓名或外部 ID…"
              className="w-64"
            />
            <DataTablePro
              className="min-h-0 flex-1"
              columns={bindingColumns}
              data={bindingQuery.data?.items ?? []}
              rowKey={(row) => row.bindingId}
              loading={bindingQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={bindingQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>
    </div>
  );
}
