import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { IconRefresh } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import request from '@/services/api/request';
import type { PageResult } from '@/services/system/types';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

interface ImportTaskVO {
  taskId: number;
  taskNo?: string;
  bizType?: string;
  bizName?: string;
  fileName?: string;
  status?: string;
  totalRows?: number;
  successRows?: number;
  failRows?: number;
  operatorName?: string;
  createBy?: string;
  createTime?: string;
}

export default function ImportCenterPage() {
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  const query = useQuery({
    queryKey: ['storage', 'import-tasks', pageNum, pageSize],
    queryFn: () =>
      request.get<PageResult<ImportTaskVO>>('/oa/system/import/list', {
        params: { pageNum, pageSize },
        silent: true,
      }),
  });

  const columns: DataTableColumn<ImportTaskVO>[] = [
    { key: 'fileName', title: '导入文件', render: (row) => <span className="font-medium">{row.fileName || row.taskNo || `任务 #${row.taskId}`}</span> },
    { key: 'bizType', title: '业务类型', width: 150, render: (row) => <Badge tone="info">{row.bizName || row.bizType || '-'}</Badge> },
    {
      key: 'progress',
      title: '成功 / 失败 / 总行数',
      render: (row) => (
        <span className="tabular-nums text-xs">
          {row.successRows ?? 0} / {row.failRows ?? 0} / {row.totalRows ?? 0}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => (
        <Badge tone={row.status === 'SUCCESS' ? 'success' : row.status === 'FAILED' ? 'danger' : 'warning'} dot>
          {labelOf(row.status, COMMON_STATUS_LABELS, '-')}
        </Badge>
      ),
    },
    { key: 'createTime', title: '提交时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="数据批量导入中心"
        actions={
          <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
            <IconRefresh className="size-3.5" />
            刷新
          </Button>
        }
      />
      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={query.data?.items ?? []}
          rowKey={(row) => row.taskId}
          loading={query.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={query.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
          emptyTitle="暂无导入任务"
          emptyDescription="在各业务模块发起 Excel 批量导入后可在此追踪进度与失败明细"
        />
      </div>
    </div>
  );
}
