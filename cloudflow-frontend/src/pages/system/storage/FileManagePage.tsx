import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconDownload,
  IconEdit,
  IconEye,
  IconPlugConnected,
  IconPlus,
  IconRefresh,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Card } from '@/components/ui/card';
import { toast } from '@/components/ui/toast';
import { useRouteTab } from '@/hooks/useRouteTab';
import {
  deleteFileConfig,
  deleteSystemFiles,
  getFileConfigPage,
  getFileWorkspace,
  issueFileDownloadTicket,
  issueFilePreviewTicket,
  refreshStorageSummary,
  saveFileConfig,
  testFileConfig,
  uploadSystemFile,
  type SysFileConfigVO,
  type SysFileVO,
} from '@/services/system/storage';
import { getErrorMessage } from '@/utils/errorMessage';

function formatBytes(bytes?: number) {
  if (!bytes || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  if (bytes < 1024 * 1024 * 1024) return `${(bytes / 1024 / 1024).toFixed(2)} MB`;
  return `${(bytes / 1024 / 1024 / 1024).toFixed(2)} GB`;
}

interface FileConfigFormState {
  configId?: number;
  version?: number;
  configCode: string;
  configName: string;
  storageType: string;
  masterFlag: number;
  endpoint: string;
  region: string;
  bucket: string;
  accessKey: string;
  secretKey: string;
  basePath: string;
  domain: string;
  maxFileSize: string;
  allowedExtensions: string;
  accessPolicy: string;
  status: string;
  remark: string;
}

const DEFAULT_CONFIG_FORM: FileConfigFormState = {
  configCode: '',
  configName: '',
  storageType: 'LOCAL',
  masterFlag: 0,
  endpoint: '',
  region: '',
  bucket: '',
  accessKey: '',
  secretKey: '',
  basePath: '/data/cloudflow/files',
  domain: '',
  maxFileSize: '52428800',
  allowedExtensions: 'pdf,doc,docx,xls,xlsx,png,jpg,jpeg,zip',
  accessPolicy: 'PRIVATE',
  status: '0',
  remark: '',
};

export default function FileManagePage({ defaultTab = 'files' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const fileInputRef = React.useRef<HTMLInputElement>(null);
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['files', 'configs']);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');

  const [previewFile, setPreviewFile] = React.useState<{ title: string; url: string; contentType?: string } | null>(null);
  const [configDialogOpen, setConfigDialogOpen] = React.useState(false);
  const [isConfigEdit, setIsConfigEdit] = React.useState(false);
  const [configForm, setConfigForm] = React.useState<FileConfigFormState>(DEFAULT_CONFIG_FORM);
  const [deleteTarget, setDeleteTarget] = React.useState<
    | { kind: 'file'; file: SysFileVO }
    | { kind: 'config'; config: SysFileConfigVO }
    | null
  >(null);

  const workspaceQuery = useQuery({
    queryKey: ['files', 'workspace', pageNum, pageSize, keyword],
    queryFn: () => getFileWorkspace({ pageNum, pageSize, fileName: keyword.trim() || undefined }),
    enabled: activeTab === 'files',
  });

  const configsQuery = useQuery({
    queryKey: ['files', 'configs', pageNum, pageSize],
    queryFn: () => getFileConfigPage({ pageNum, pageSize }),
    enabled: activeTab === 'configs',
  });

  const uploadMutation = useMutation({
    mutationFn: (file: File) => uploadSystemFile(file),
    onSuccess: async () => {
      toast.success('文件上传成功');
      await queryClient.invalidateQueries({ queryKey: ['files', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '上传失败')),
  });

  const deleteFileMutation = useMutation({
    mutationFn: (id: number) => deleteSystemFiles([id]),
    onSuccess: async () => {
      toast.success('文件已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['files', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const previewMutation = useMutation({
    mutationFn: async (row: SysFileVO) => {
      const ticket = await issueFilePreviewTicket(row.fileId);
      const url = ticket.previewUrl
        || (ticket.previewToken && ticket.signature
          ? `/api/auth/system/file/preview-content?previewToken=${encodeURIComponent(ticket.previewToken)}&signature=${encodeURIComponent(ticket.signature)}`
          : `/api/auth/system/files/${row.fileId}/content`);
      return { title: row.fileName, url, contentType: ticket.contentType || row.fileType };
    },
    onSuccess: (data) => setPreviewFile(data),
    onError: (err) => toast.error(getErrorMessage(err, '获取文件预览凭证失败')),
  });

  const downloadMutation = useMutation({
    mutationFn: async (row: SysFileVO) => {
      const ticket = await issueFileDownloadTicket(row.fileId);
      const targetUrl = ticket.downloadUrl
        || ticket.url
        || (ticket.token ? `/api/auth/system/file/download?token=${encodeURIComponent(ticket.token)}` : `/api/auth/system/files/${row.fileId}/content`);
      window.open(targetUrl.startsWith('/') && !targetUrl.startsWith('/api/') ? `/api${targetUrl}` : targetUrl, '_blank');
    },
    onError: (err) => toast.error(getErrorMessage(err, '获取下载链接失败')),
  });

  const refreshQuotaMutation = useMutation({
    mutationFn: () => refreshStorageSummary(),
    onSuccess: async () => {
      toast.success('存储配额已刷新');
      await queryClient.invalidateQueries({ queryKey: ['files', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '刷新失败')),
  });

  const saveConfigMutation = useMutation({
    mutationFn: () => {
      if (!configForm.configCode.trim() || !configForm.configName.trim()) {
        throw new Error('请填写存储配置编码和名称');
      }
      return saveFileConfig(
        {
          configId: isConfigEdit ? configForm.configId : undefined,
          version: isConfigEdit ? (configForm.version ?? 0) : 0,
          configCode: configForm.configCode.trim(),
          configName: configForm.configName.trim(),
          storageType: configForm.storageType,
          masterFlag: configForm.masterFlag,
          endpoint: configForm.endpoint.trim() || undefined,
          region: configForm.region.trim() || undefined,
          bucket: configForm.bucket.trim() || undefined,
          accessKey: configForm.accessKey.trim() || undefined,
          secretKey: configForm.secretKey.trim() || undefined,
          basePath: configForm.basePath.trim() || undefined,
          domain: configForm.domain.trim() || undefined,
          maxFileSize: configForm.maxFileSize ? Number(configForm.maxFileSize) : undefined,
          allowedExtensions: configForm.allowedExtensions.trim() || undefined,
          accessPolicy: configForm.accessPolicy,
          status: configForm.status,
          remark: configForm.remark.trim() || undefined,
        },
        isConfigEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isConfigEdit ? '存储配置已更新' : '存储配置已创建');
      setConfigDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['files', 'configs'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存存储配置失败')),
  });

  const testConfigMutation = useMutation({
    mutationFn: (id: number) => testFileConfig(id),
    onSuccess: () => toast.success('存储通道连通正常'),
    onError: (err) => toast.error(getErrorMessage(err, '连通测试失败')),
  });

  const deleteConfigMutation = useMutation({
    mutationFn: (id: number) => deleteFileConfig(id),
    onSuccess: async () => {
      toast.success('存储配置已删除');
      await queryClient.invalidateQueries({ queryKey: ['files', 'configs'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除存储配置失败')),
  });

  const openCreateConfig = () => {
    setIsConfigEdit(false);
    setConfigForm(DEFAULT_CONFIG_FORM);
    setConfigDialogOpen(true);
  };

  const openEditConfig = (row: SysFileConfigVO) => {
    setIsConfigEdit(true);
    setConfigForm({
      configId: row.configId,
      version: row.version ?? 0,
      configCode: row.configCode,
      configName: row.configName,
      storageType: row.storageType || 'LOCAL',
      masterFlag: row.masterFlag ?? 0,
      endpoint: row.endpoint || '',
      region: row.region || '',
      bucket: row.bucket || '',
      accessKey: '',
      secretKey: '',
      basePath: row.basePath || '',
      domain: row.domain || '',
      maxFileSize: row.maxFileSize != null ? String(row.maxFileSize) : '',
      allowedExtensions: row.allowedExtensions || '',
      accessPolicy: row.accessPolicy || 'PRIVATE',
      status: row.status || '0',
      remark: row.remark || '',
    });
    setConfigDialogOpen(true);
  };

  const summary = workspaceQuery.data?.storageSummary;

  const fileColumns: DataTableColumn<SysFileVO>[] = [
    { key: 'fileName', title: '文件名称', render: (row) => <span className="font-medium">{row.fileName}</span> },
    { key: 'fileType', title: '类型', width: 100, render: (row) => <Badge tone="neutral">{row.fileType || '-'}</Badge> },
    { key: 'fileSize', title: '大小', width: 100, render: (row) => <span className="tabular-nums text-xs">{formatBytes(row.fileSize)}</span> },
    { key: 'storageType', title: '存储引擎', width: 100, render: (row) => <Badge tone="info">{row.storageType || 'LOCAL'}</Badge> },
    { key: 'createBy', title: '上传人', width: 100, render: (row) => <span>{row.createBy || '-'}</span> },
    { key: 'createTime', title: '上传时间', width: 160, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 145,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="在线预览" onClick={() => previewMutation.mutate(row)}>
            <IconEye className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="安全下载" onClick={() => downloadMutation.mutate(row)}>
            <IconDownload className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget({ kind: 'file', file: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const configColumns: DataTableColumn<SysFileConfigVO>[] = [
    { key: 'configCode', title: '配置编码', render: (row) => <span className="font-mono text-xs">{row.configCode}</span> },
    { key: 'configName', title: '配置名称', render: (row) => <span className="font-medium">{row.configName}</span> },
    { key: 'storageType', title: '存储类型', width: 100, render: (row) => <Badge tone="info">{row.storageType}</Badge> },
    { key: 'bucket', title: 'Bucket / 路径', render: (row) => <span className="font-mono text-xs text-muted-foreground">{row.bucket || row.basePath || '-'}</span> },
    { key: 'master', title: '主通道', width: 85, render: (row) => row.masterFlag === 1 ? <Badge tone="success">主通道</Badge> : <Badge tone="neutral">备选</Badge> },
    {
      key: 'actions',
      title: '操作',
      width: 170,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => testConfigMutation.mutate(row.configId)}>
            <IconPlugConnected className="size-3.5" />
            测试
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEditConfig(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget({ kind: 'config', config: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const isImagePreview = Boolean(previewFile?.contentType?.toLowerCase().startsWith('image/') || /\.(png|jpe?g|gif|webp|svg)$/i.test(previewFile?.title || ''));

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="文件与存储管理"
        subtitle="集中管理业务附件、签名预览下载票据及本地/对象存储多通道配置"
        actions={
          <>
            <input
              ref={fileInputRef}
              type="file"
              className="hidden"
              onChange={(e) => {
                const f = e.target.files?.[0];
                if (f) uploadMutation.mutate(f);
                e.target.value = '';
              }}
            />
            <Button size="sm" variant="outline" onClick={() => refreshQuotaMutation.mutate()}>
              <IconRefresh className="size-3.5" />
              刷新配额
            </Button>
            {activeTab === 'configs' ? (
              <Button size="sm" onClick={openCreateConfig}>
                <IconPlus className="size-3.5" />
                新建存储配置
              </Button>
            ) : (
              <Button size="sm" onClick={() => fileInputRef.current?.click()}>
                <IconUpload className="size-3.5" />
                上传文件
              </Button>
            )}
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        {summary ? (
          <Card className="flex flex-wrap items-center justify-between gap-4 p-3 text-xs">
            <div>
              <span className="text-muted-foreground">租户存储配额：</span>
              <span className="font-semibold tabular-nums">
                {formatBytes(summary.storageUsed)} / {formatBytes(summary.storageLimit)}
              </span>
            </div>
            <div>
              <span className="text-muted-foreground">文件总数：</span>
              <span className="font-semibold tabular-nums">{summary.fileCount ?? workspaceQuery.data?.page.total ?? 0}</span>
            </div>
          </Card>
        ) : null}

        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="files">文件列表</TabsTrigger>
            <TabsTrigger value="configs">存储通道配置</TabsTrigger>
          </TabsList>

          <TabsContent value="files" className="flex min-h-0 flex-1 flex-col gap-2.5">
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

      <Dialog open={Boolean(previewFile)} onOpenChange={(open) => { if (!open) setPreviewFile(null); }}>
        <DialogContent className="w-[820px] max-w-[92vw]">
          <DialogHeader>
            <DialogTitle>文件预览：{previewFile?.title}</DialogTitle>
          </DialogHeader>
          <div className="h-[62vh] overflow-auto rounded border border-border bg-muted/20">
            {previewFile ? (
              isImagePreview ? (
                <div className="flex h-full items-center justify-center p-4">
                  <img src={previewFile.url} alt={previewFile.title} className="max-h-full max-w-full object-contain" />
                </div>
              ) : (
                <iframe title={previewFile.title} src={previewFile.url} className="h-full w-full border-0 bg-white" />
              )
            ) : null}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setPreviewFile(null)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={configDialogOpen} onOpenChange={setConfigDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader><DialogTitle>{isConfigEdit ? '编辑存储配置' : '新建存储配置'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">配置编码 *</label>
              <Input value={configForm.configCode} disabled={isConfigEdit} onChange={(e) => setConfigForm((p) => ({ ...p, configCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">配置名称 *</label>
              <Input value={configForm.configName} onChange={(e) => setConfigForm((p) => ({ ...p, configName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">存储类型</label>
              <Select value={configForm.storageType} onValueChange={(v) => setConfigForm((p) => ({ ...p, storageType: String(v ?? 'LOCAL') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="LOCAL">本地存储 (LOCAL)</SelectItem>
                  <SelectItem value="MINIO">MinIO (S3)</SelectItem>
                  <SelectItem value="OSS">阿里云 OSS</SelectItem>
                  <SelectItem value="COS">腾讯云 COS</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">是否主通道</label>
              <Select value={String(configForm.masterFlag)} onValueChange={(v) => setConfigForm((p) => ({ ...p, masterFlag: Number(v ?? 0) }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="1">设为主通道</SelectItem>
                  <SelectItem value="0">备选通道</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">Endpoint</label>
              <Input value={configForm.endpoint} onChange={(e) => setConfigForm((p) => ({ ...p, endpoint: e.target.value }))} placeholder="https://oss-cn-hangzhou.aliyuncs.com" />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">Bucket</label>
              <Input value={configForm.bucket} onChange={(e) => setConfigForm((p) => ({ ...p, bucket: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">Access Key（留空保持不变）</label>
              <Input value={configForm.accessKey} onChange={(e) => setConfigForm((p) => ({ ...p, accessKey: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">Secret Key（留空保持不变）</label>
              <Input type="password" value={configForm.secretKey} onChange={(e) => setConfigForm((p) => ({ ...p, secretKey: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">基础目录 (Base Path)</label>
              <Input value={configForm.basePath} onChange={(e) => setConfigForm((p) => ({ ...p, basePath: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">访问域名</label>
              <Input value={configForm.domain} onChange={(e) => setConfigForm((p) => ({ ...p, domain: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">单文件上限（字节）</label>
              <Input type="number" value={configForm.maxFileSize} onChange={(e) => setConfigForm((p) => ({ ...p, maxFileSize: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">允许后缀</label>
              <Input value={configForm.allowedExtensions} onChange={(e) => setConfigForm((p) => ({ ...p, allowedExtensions: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">备注</label>
              <Input value={configForm.remark} onChange={(e) => setConfigForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setConfigDialogOpen(false)}>取消</Button>
            <Button disabled={saveConfigMutation.isPending} onClick={() => saveConfigMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title={deleteTarget?.kind === 'file' ? '删除托管文件' : '删除存储通道配置'}
        description={
          deleteTarget?.kind === 'file'
            ? `确定删除文件「${deleteTarget.file.fileName || `#${deleteTarget.file.fileId}`}」吗？删除后将无法恢复。`
            : `确定删除存储通道「${deleteTarget?.config.configName ?? ''}（${deleteTarget?.config.configCode ?? ''}）」吗？`
        }
        destructive
        confirmLabel="确认删除"
        loading={deleteFileMutation.isPending || deleteConfigMutation.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          if (deleteTarget.kind === 'file') {
            deleteFileMutation.mutate(deleteTarget.file.fileId);
          } else {
            deleteConfigMutation.mutate(deleteTarget.config.configId, { onSuccess: () => setDeleteTarget(null) });
          }
        }}
      />
    </div>
  );
}
