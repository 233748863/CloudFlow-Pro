import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { IconDownload, IconFileSpreadsheet, IconRefresh, IconUpload } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { ImportTaskModal } from '@/components/patterns/import-export/ImportTaskModal';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import request from '@/services/http';
import { COMMON_STATUS_LABELS, OA_BIZ_TYPE_LABELS, labelOf } from '@/lib/enum-labels';

interface ImportTaskVO {
  taskId: number;
  taskNo?: string;
  bizType?: string;
  fileName?: string;
  status?: string;
  totalRows?: number;
  successRows?: number;
  failRows?: number;
  invalidRows?: number;
  createBy?: string;
  createTime?: string;
}

interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

const SERVICE_OPTIONS = [
  { value: '/oa', label: 'OA 行政与财务服务' },
  { value: '/hr', label: 'HR 人力资源服务' },
  { value: '/crm', label: 'CRM 客户关系服务' },
];

export default function ImportCenterPage() {
  const queryClient = useQueryClient();
  const [servicePrefix, setServicePrefix] = React.useState('/oa');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [bizType, setBizType] = React.useState('ALL');
  const [importOpen, setImportOpen] = React.useState(false);

  const typesQuery = useQuery({
    queryKey: ['import', 'types', servicePrefix],
    queryFn: async () => {
      const raw = await request.get<Array<{ bizType: string; bizName?: string }> | Record<string, string>>(
        `${servicePrefix}/system/import/types`,
        { silent: true },
      );
      if (Array.isArray(raw)) return raw;
      if (raw && typeof raw === 'object') {
        return Object.entries(raw).map(([k, v]) => ({ bizType: k, bizName: String(v) }));
      }
      return [];
    },
  });

  const tasksQuery = useQuery({
    queryKey: ['import', 'tasks', servicePrefix, pageNum, pageSize, bizType],
    queryFn: () =>
      request.get<PageResult<ImportTaskVO>>(`${servicePrefix}/system/import/list`, {
        params: { pageNum, pageSize, bizType: bizType === 'ALL' ? undefined : bizType },
      }),
  });

  const handleDownloadErrors = (taskId: number) => {
    window.open(`/api${servicePrefix}/system/import/${taskId}/errors/file`, '_blank');
  };

  const handleDownloadTemplate = (typeCode: string) => {
    window.open(`/api${servicePrefix}/system/import/${encodeURIComponent(typeCode)}/template`, '_blank');
  };

  const taskRows = tasksQuery.data?.items ?? [];
  const totalImportedSuccess = React.useMemo(
    () => taskRows.reduce((sum, row) => sum + (row.successRows ?? 0), 0),
    [taskRows],
  );
  const totalImportedFailed = React.useMemo(
    () => taskRows.reduce((sum, row) => sum + (row.failRows ?? row.invalidRows ?? 0), 0),
    [taskRows],
  );

  const columns: DataTableColumn<ImportTaskVO>[] = [
    { key: 'taskNo', title: '任务编号', render: (row) => <span className="font-mono text-xs">{row.taskNo || `#${row.taskId}`}</span> },
    {
      key: 'bizType',
      title: '业务类型',
      width: 140,
      render: (row) => <Badge tone="info">{labelOf(row.bizType, OA_BIZ_TYPE_LABELS)}</Badge>,
    },
    { key: 'fileName', title: '文件名称', render: (row) => <span className="font-medium">{row.fileName || '-'}</span> },
    {
      key: 'rows',
      title: '总行 / 成功 / 失败',
      width: 150,
      render: (row) => (
        <span className="tabular-nums text-xs">
          {row.totalRows ?? 0} / <span className="text-emerald-600">{row.successRows ?? 0}</span> /{' '}
          <span className="text-destructive">{row.failRows ?? row.invalidRows ?? 0}</span>
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => (
        <Badge tone={row.status === 'SUCCESS' || row.status === 'COMPLETED' ? 'success' : row.status === 'FAILED' ? 'danger' : 'info'}>
          {labelOf(row.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'createBy', title: '操作人', width: 100, render: (row) => <span>{row.createBy || '-'}</span> },
    { key: 'createTime', title: '创建时间', width: 160, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 170,
      align: 'right',
      render: (row) => {
        const failCount = (row.failRows ?? 0) + (row.invalidRows ?? 0);
        return (
          <div className="flex items-center justify-end gap-1">
            {row.bizType ? (
              <Button size="xs" variant="ghost" onClick={() => handleDownloadTemplate(row.bizType!)}>
                <IconFileSpreadsheet className="size-3.5" />
                模板
              </Button>
            ) : null}
            {failCount > 0 ? (
              <Button size="xs" variant="outline" onClick={() => handleDownloadErrors(row.taskId)}>
                <IconDownload className="size-3.5" />
                错误明细
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="数据导入中心"
        subtitle="跨 OA、HR、CRM 服务统一执行 Excel 模板下载、异步批量导入与错误行明细回溯"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void tasksQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => setImportOpen(true)}>
              <IconUpload className="size-3.5" />
              新建导入任务
            </Button>
          </>
        }
        filterBar={
          <div className="flex flex-wrap items-center gap-2">
            <Select
              value={servicePrefix}
              onValueChange={(v) => {
                setServicePrefix(String(v ?? '/oa'));
                setBizType('ALL');
                setPageNum(1);
              }}
            >
              <SelectTrigger className="w-48"><SelectValue placeholder="业务模块" /></SelectTrigger>
              <SelectContent>
                {SERVICE_OPTIONS.map((opt) => (
                  <SelectItem key={opt.value} value={opt.value}>{opt.label}</SelectItem>
                ))}
              </SelectContent>
            </Select>
            <Select value={bizType} onValueChange={(v) => { setBizType(String(v ?? 'ALL')); setPageNum(1); }}>
              <SelectTrigger className="w-48"><SelectValue placeholder="业务数据类型" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">全部导入类型</SelectItem>
                {(typesQuery.data ?? []).map((opt) => (
                  <SelectItem key={opt.bizType} value={opt.bizType}>
                    {opt.bizName || labelOf(opt.bizType, OA_BIZ_TYPE_LABELS)}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            {bizType !== 'ALL' ? (
              <Button size="xs" variant="outline" onClick={() => handleDownloadTemplate(bizType)}>
                <IconDownload className="size-3.5" />
                下载当前模板
              </Button>
            ) : null}
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <KpiBoard
          items={[
            { id: 'total', label: '导入任务总数', value: tasksQuery.data?.total ?? taskRows.length, tone: 'info' },
            { id: 'types', label: '当前服务可用模板', value: (typesQuery.data ?? []).length, tone: 'default' },
            { id: 'successRows', label: '当前页成功行数', value: totalImportedSuccess, tone: 'success' },
            { id: 'failRows', label: '当前页失败行数', value: totalImportedFailed, tone: totalImportedFailed > 0 ? 'danger' : 'warning' },
          ]}
        />
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={taskRows}
          rowKey={(row) => row.taskId}
          loading={tasksQuery.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={tasksQuery.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
        />
      </div>

      <ImportTaskModal
        open={importOpen}
        onOpenChange={setImportOpen}
        servicePrefix={servicePrefix}
        defaultBizType={bizType === 'ALL' ? undefined : bizType}
        onCompleted={() => void queryClient.invalidateQueries({ queryKey: ['import', 'tasks'] })}
      />
    </div>
  );
}
