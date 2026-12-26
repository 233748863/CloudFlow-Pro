import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useQuery } from '@tanstack/react-query';
import { IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import {
  getAuditLogPage,
  getLoginLogPage,
  getOperationLogPage,
  type SysAuditLogVO,
  type SysLoginLogVO,
  type SysOperationLogVO,
} from '@/services/system/security';

export default function LogAuditCenterPage({ defaultTab = 'operations' }: { defaultTab?: string } = {}) {
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['operations', 'logins', 'audits']);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [selectedAudit, setSelectedAudit] = React.useState<SysAuditLogVO | null>(null);

  const opQuery = useQuery({
    queryKey: ['security', 'op-logs', pageNum, pageSize, keyword],
    queryFn: () => getOperationLogPage({ pageNum, pageSize, title: keyword.trim() || undefined }),
    enabled: activeTab === 'operations',
  });

  const loginQuery = useQuery({
    queryKey: ['security', 'login-logs', pageNum, pageSize, keyword],
    queryFn: () => getLoginLogPage({ pageNum, pageSize, username: keyword.trim() || undefined }),
    enabled: activeTab === 'logins',
  });

  const auditQuery = useQuery({
    queryKey: ['security', 'audit-logs', pageNum, pageSize, keyword],
    queryFn: () => getAuditLogPage({ pageNum, pageSize, bizModule: keyword.trim() || undefined }),
    enabled: activeTab === 'audits',
  });

  const opColumns: DataTableColumn<SysOperationLogVO>[] = [
    { key: 'title', title: '操作标题', render: (row) => <span className="font-medium">{row.title || row.requestUrl || '-'}</span> },
    { key: 'requestMethod', title: '方法', width: 80, render: (row) => <Badge tone="info">{row.requestMethod || '-'}</Badge> },
    { key: 'createBy', title: '操作人', width: 100, render: (row) => <span>{row.createBy || '-'}</span> },
    { key: 'clientIp', title: '客户端 IP', width: 130, render: (row) => <span className="font-mono text-xs">{row.clientIp || row.traceId || '-'}</span> },
    {
      key: 'durationMs',
      title: '耗时(ms)',
      width: 90,
      render: (row) => (
        <Badge tone={(row.durationMs ?? row.time ?? 0) > 1000 ? 'warning' : 'neutral'}>
          {row.durationMs ?? row.time ?? 0} ms
        </Badge>
      ),
    },
    { key: 'createTime', title: '时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
  ];

  const loginColumns: DataTableColumn<SysLoginLogVO>[] = [
    {
      key: 'username',
      title: '登录账号',
      render: (row) => (
        <div>
          <div className="font-medium">{row.nickName || row.username}</div>
          <div className="font-mono text-xs text-muted-foreground">{row.username}</div>
        </div>
      ),
    },
    { key: 'loginIp', title: '登录 IP', width: 140, render: (row) => <span className="font-mono text-xs">{row.loginIp || '-'}</span> },
    { key: 'networkSegment', title: '网段', width: 140, render: (row) => <span className="font-mono text-xs text-muted-foreground">{row.networkSegment || '-'}</span> },
    { key: 'locationLabel', title: '登录归属地', render: (row) => <span>{row.locationLabel || '-'}</span> },
    { key: 'loginTime', title: '登录时间', width: 170, render: (row) => <span className="text-muted-foreground">{row.loginTime || row.createTime || '-'}</span> },
  ];

  const auditColumns: DataTableColumn<SysAuditLogVO>[] = [
    { key: 'bizModule', title: '业务域', width: 100, render: (row) => <Badge tone="info">{row.bizModule || '-'}</Badge> },
    { key: 'auditName', title: '审计事项', render: (row) => <span className="font-medium">{row.auditName || '-'}</span> },
    { key: 'auditField', title: '变更字段', render: (row) => <span className="font-mono text-xs">{row.auditField || '-'}</span> },
    {
      key: 'highRisk',
      title: '风险级别',
      width: 95,
      render: (row) => (
        <Badge tone={row.highRisk === 1 ? 'danger' : 'neutral'}>
          {row.riskLevel || (row.highRisk === 1 ? '高风险' : '常规')}
        </Badge>
      ),
    },
    { key: 'createBy', title: '操作人', width: 100, render: (row) => <span>{row.createBy || '-'}</span> },
    { key: 'createTime', title: '审计时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
  ];

  const handleRefresh = () => {
    if (activeTab === 'operations') void opQuery.refetch();
    else if (activeTab === 'logins') void loginQuery.refetch();
    else void auditQuery.refetch();
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="操作与合规审计中心"
        badge={<Badge tone="neutral">只读合规归档</Badge>}
        actions={
          <Button size="sm" variant="outline" onClick={handleRefresh}>
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
            placeholder={
              activeTab === 'operations'
                ? '搜索操作标题…'
                : activeTab === 'logins'
                  ? '搜索登录账号…'
                  : '搜索业务域…'
            }
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); setKeyword(''); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="operations">操作日志</TabsTrigger>
            <TabsTrigger value="logins">登录安全历史</TabsTrigger>
            <TabsTrigger value="audits">敏感字段审计</TabsTrigger>
          </TabsList>

          <TabsContent value="operations" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={opColumns}
              data={opQuery.data?.items ?? []}
              rowKey={(row) => row.logId}
              loading={opQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={opQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="logins" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={loginColumns}
              data={loginQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={loginQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={loginQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="audits" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={auditColumns}
              data={auditQuery.data?.items ?? []}
              rowKey={(row) => row.auditId}
              loading={auditQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={auditQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
              onRowClick={(row) => setSelectedAudit(row)}
              activeRowKey={selectedAudit?.auditId}
            />
          </TabsContent>
        </Tabs>
      </div>

      <DetailDrawer
        open={Boolean(selectedAudit)}
        onOpenChange={(open) => { if (!open) setSelectedAudit(null); }}
        title={`审计变更比对 - ${selectedAudit?.auditName || ''}`}
        description={`${selectedAudit?.bizModule || ''} · ${selectedAudit?.createTime || ''}`}
        size="lg"
      >
        <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
          <div>
            <div className="mb-1 text-xs font-semibold text-muted-foreground">变更前 (Before)</div>
            <pre className="max-h-80 overflow-auto rounded-[6px] border border-border bg-muted/40 p-3 font-mono text-xs">
              {selectedAudit?.beforeJson || selectedAudit?.beforeVal || '-'}
            </pre>
          </div>
          <div>
            <div className="mb-1 text-xs font-semibold text-muted-foreground">变更后 (After)</div>
            <pre className="max-h-80 overflow-auto rounded-[6px] border border-border bg-muted/40 p-3 font-mono text-xs">
              {selectedAudit?.afterJson || selectedAudit?.afterVal || '-'}
            </pre>
          </div>
        </div>
      </DetailDrawer>
    </div>
  );
}
