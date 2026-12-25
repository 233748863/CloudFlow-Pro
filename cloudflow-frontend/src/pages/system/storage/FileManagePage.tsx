import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlugConnected, IconRefresh, IconTrash, IconUpload } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Card, CardContent } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  deleteFileConfig,
  deleteSystemFiles,
  getFileConfigPage,
  getFileWorkspace,
  refreshStorageSummary,
  testFileConfig,
  uploadSystemFile,
  type SysFileConfigVO,
  type SysFileVO,
} from '@/services/system/storage';
import { getErrorMessage } from '@/utils/errorMessage';

function formatSize(bytes?: number) {
  if (!bytes || bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB'];
  const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
  return `${(bytes / Math.pow(1024, i)).toFixed(1)} ${units[i]}`;
}

export default function FileManagePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('files');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const fileInputRef = React.useRef<HTMLInputElement>(null);

  const workspaceQuery = useQuery({
    queryKey: ['storage', 'workspace', pageNum, pageSize, keyword],
    queryFn: () => getFileWorkspace({ pageNum, pageSize, fileName: keyword.trim() || undefined }),
    enabled: activeTab === 'files',
  });

  const configsQuery = useQuery({
    queryKey: ['storage', 'configs', pageNum, pageSize],
    queryFn: () => getFileConfigPage({ pageNum, pageSize }),
    enabled: activeTab === 'configs',
  });

  const uploadMutation = useMutation({
    mutationFn: (file: File) => uploadSystemFile(file),
    onSuccess: async () => {
      toast.success('文件上传成功');
      await queryClient.invalidateQueries({ queryKey: ['storage', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '文件上传失败')),
  });

  const deleteFileMutation = useMutation({
    mutationFn: (fileId: number) => deleteSystemFiles([fileId]),
    onSuccess: async () => {
      toast.success('文件已删除');
      await queryClient.invalidateQueries({ queryKey: ['storage', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除文件失败')),
  });

  const refreshQuotaMutation = useMutation({
    mutationFn: refreshStorageSummary,
    onSuccess: async () => {
      toast.success('存储配额已重新核算');
      await queryClient.invalidateQueries({ queryKey: ['storage', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '刷新存储统计失败')),
  });

  const testConfigMutation = useMutation({
    mutationFn: (configId: number) => testFileConfig(configId),
    onSuccess: () => toast.success('存储通道连接测试通过'),
    onError: (err) => toast.error(getErrorMessage(err, '连接测试失败')),
  });

  const deleteConfigMutation = useMutation({
    mutationFn: (configId: number) => deleteFileConfig(configId),
    onSuccess: async () => {
      toast.success('存储配置已删除');
      await queryClient.invalidateQueries({ queryKey: ['storage', 'configs'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除配置失败')),
  });

  const summary = workspaceQuery.data?.storageSummary;
  const usedPct = summary?.storageLimit
    ? Math.min(100, Math.round(((summary.storageUsed ?? 0) / summary.storageLimit) * 100))
    : 0;

  const fileColumns: DataTableColumn<SysFileVO>[] = [
    { key: 'fileName', title: '文件名', render: (row) => <span className="font-medium">{row.fileName}</span> },
    { key: 'fileType', title: '类型', width: 90, render: (row) => <Badge tone="neutral">{row.fileType || '-'}</Badge> },
    { key: 'fileSize', title: '大小', width: 95, render: (row) => <span className="tabular-nums">{formatSize(row.fileSize)}</span> },
    { key: 'storageType', title: '存储引擎', width: 95, render: (row) => <Badge tone="info">{row.storageType || 'LOCAL'}</Badge> },
    { key: 'createBy', title: '上传人', width: 100, render: (row) => <span>{row.createBy || '-'}</span> },
    { key: 'createTime', title: '上传时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 80,
      align: 'right',
      render: (row) => (
        <Button size="icon-xs" variant="ghost" onClick={() => deleteFileMutation.mutate(row.fileId)}>
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  const configColumns: DataTableColumn<SysFileConfigVO>[] = [
    { key: 'configCode', title: '编码', render: (row) => <span className="font-mono text-xs">{row.configCode}</span> },
    { key: 'configName', title: '名称', render: (row) => <span className="font-medium">{row.configName}</span> },
    { key: 'storageType', title: '引擎', width: 90, render: (row) => <Badge tone="info">{row.storageType}</Badge> },
    { key: 'bucket', title: '存储桶 / 目录', render: (row) => <span className="font-mono text-xs">{row.bucket || row.basePath || '-'}</span> },
    { key: 'masterFlag', title: '主配置', width: 85, render: (row) => (row.masterFlag === 1 ? <Badge tone="success">主存储</Badge> : <Badge tone="neutral">备用</Badge>) },
    {
      key: 'actions',
      title: '操作',
      width: 120,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="测试连接" onClick={() => testConfigMutation.mutate(row.configId)}>
            <IconPlugConnected className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => deleteConfigMutation.mutate(row.configId)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="文件与对象存储中心"
        actions={
          <>
            <input
              ref={fileInputRef}
              type="file"
              className="hidden"
              onChange={(e) => {
                const file = e.target.files?.[0];
                if (file) uploadMutation.mutate(file);
                e.target.value = '';
              }}
            />
            <Button size="sm" variant="outline" onClick={() => refreshQuotaMutation.mutate()}>
              <IconRefresh className="size-3.5" />
              刷新配额
            </Button>
            <Button size="sm" disabled={uploadMutation.isPending} onClick={() => fileInputRef.current?.click()}>
              <IconUpload className="size-3.5" />
              上传文件
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="files">文件资源库</TabsTrigger>
            <TabsTrigger value="configs">存储引擎配置</TabsTrigger>
          </TabsList>

          <TabsContent value="files" className="flex min-h-0 flex-1 flex-col gap-3">
            {summary ? (
              <Card>
                <CardContent className="flex flex-wrap items-center justify-between gap-4 py-2.5">
                  <div className="text-xs">
                    <span className="font-medium text-foreground">租户存储空间：</span>
                    <span className="tabular-nums text-muted-foreground">
                      已用 {formatSize(summary.storageUsed)} / 上限 {summary.storageLimit ? formatSize(summary.storageLimit) : '不限'}
                    </span>
                  </div>
                  <div className="h-2 w-52 overflow-hidden rounded-full bg-muted">
                    <div className="h-full bg-primary transition-all" style={{ width: `${usedPct}%` }} />
                  </div>
                </CardContent>
              </Card>
            ) : null}

            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索文件名…"
              className="w-64"
            />

            <DataTablePro
              className="min-h-0 flex-1"
              columns={fileColumns}
              data={workspaceQuery.data?.page.items ?? []}
              rowKey={(row) => row.fileId}
              loading={workspaceQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={workspaceQuery.data?.page.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="configs" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={configColumns}
              data={configsQuery.data?.items ?? []}
              rowKey={(row) => row.configId}
              loading={configsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={configsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>
    </div>
  );
}
