import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlugConnected, IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import request from '@/services/api/request';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

interface DataSourceConfigItem {
  configId: number;
  tenantId?: number;
  sourceCode?: string;
  sourceName?: string;
  dbType?: string;
  jdbcUrl?: string;
  username?: string;
  status?: string;
  lastTestStatus?: string;
  lastTestMessage?: string;
  version?: number;
}

interface DataSourceOverviewResponse {
  items?: DataSourceConfigItem[];
  records?: DataSourceConfigItem[];
  page?: { items?: DataSourceConfigItem[]; total?: number };
  total?: number;
}

export default function DataSourcePage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');

  const query = useQuery({
    queryKey: ['tenant', 'data-sources', pageNum, pageSize, keyword],
    queryFn: () =>
      request.get<DataSourceOverviewResponse>('/auth/system/data-source/list', {
        params: { pageNum, pageSize, keyword: keyword.trim() || undefined },
      }),
  });

  const rows = query.data?.page?.items ?? query.data?.items ?? query.data?.records ?? [];
  const total = query.data?.page?.total ?? query.data?.total ?? rows.length;

  const testMutation = useMutation({
    mutationFn: (row: DataSourceConfigItem) =>
      request.post<{ ok?: boolean; message?: string }>(`/auth/system/data-source/${row.configId}/test`, {
        version: row.version ?? 0,
      }),
    onSuccess: async (res) => {
      toast.success(res?.message || '数据源连通性检测完成');
      await queryClient.invalidateQueries({ queryKey: ['tenant', 'data-sources'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '连通性测试失败')),
  });

  const columns: DataTableColumn<DataSourceConfigItem>[] = [
    { key: 'sourceCode', title: '数据源编码', render: (row) => <span className="font-mono text-xs">{row.sourceCode || row.configId}</span> },
    { key: 'sourceName', title: '名称', render: (row) => <span className="font-medium">{row.sourceName || '-'}</span> },
    { key: 'dbType', title: '类型', width: 90, render: (row) => <Badge tone="info">{row.dbType || 'MySQL'}</Badge> },
    { key: 'jdbcUrl', title: '连接地址', render: (row) => <span className="truncate font-mono text-xs text-muted-foreground">{row.jdbcUrl || '-'}</span> },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => (
        <Badge tone={row.status === 'ACTIVE' || row.status === '0' ? 'success' : 'neutral'}>
          {labelOf(row.status, COMMON_STATUS_LABELS, '-')}
        </Badge>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <Button size="xs" variant="outline" disabled={testMutation.isPending} onClick={() => testMutation.mutate(row)}>
          <IconPlugConnected className="size-3.5" />
          测试连接
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="多数据源管理"
        actions={
          <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
            placeholder="搜索数据源名称或编码…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={rows}
          rowKey={(row) => row.configId}
          loading={query.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={total}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
        />
      </div>
    </div>
  );
}
