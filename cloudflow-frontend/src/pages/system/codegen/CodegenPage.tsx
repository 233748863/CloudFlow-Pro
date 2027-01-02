import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCode,
  IconCopy,
  IconDatabaseImport,
  IconRefresh,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import { copyToClipboard } from '@/utils/clipboard';
import { cn } from '@/lib/utils';
import {
  deleteCodegenTables,
  getCodegenDbTables,
  getCodegenTablePage,
  importCodegenTables,
  previewCodegenFiles,
  syncCodegenTable,
  type CodegenPreviewFileVO,
  type DbTableVO,
  type SysCodegenTableVO,
} from '@/services/system/codegen';
import { getErrorMessage } from '@/utils/errorMessage';

export default function CodegenPage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');

  const [importOpen, setImportOpen] = React.useState(false);
  const [dbKeyword, setDbKeyword] = React.useState('');
  const [selectedDbTables, setSelectedDbTables] = React.useState<Array<string | number>>([]);

  const [previewTable, setPreviewTable] = React.useState<SysCodegenTableVO | null>(null);
  const [activeFileIdx, setActiveFileIdx] = React.useState(0);
  const [deleteTarget, setDeleteTarget] = React.useState<SysCodegenTableVO | null>(null);

  const tablesQuery = useQuery({
    queryKey: ['codegen', 'tables', pageNum, pageSize, keyword],
    queryFn: () => getCodegenTablePage({ pageNum, pageSize, tableName: keyword.trim() || undefined }),
  });

  const dbTablesQuery = useQuery({
    queryKey: ['codegen', 'db-tables', dbKeyword],
    queryFn: () => getCodegenDbTables({ pageNum: 1, pageSize: 50, tableName: dbKeyword.trim() || undefined }),
    enabled: importOpen,
  });

  const previewQuery = useQuery({
    queryKey: ['codegen', 'preview', previewTable?.tableId],
    queryFn: () => previewCodegenFiles(previewTable!.tableId),
    enabled: Boolean(previewTable),
  });

  const importMutation = useMutation({
    mutationFn: () => importCodegenTables(selectedDbTables.map(String)),
    onSuccess: async () => {
      toast.success('数据库表导入成功');
      setImportOpen(false);
      setSelectedDbTables([]);
      await queryClient.invalidateQueries({ queryKey: ['codegen', 'tables'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '导入表失败')),
  });

  const syncMutation = useMutation({
    mutationFn: (tableId: number) => syncCodegenTable(tableId),
    onSuccess: async () => {
      toast.success('表结构同步完成');
      await queryClient.invalidateQueries({ queryKey: ['codegen', 'tables'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '同步表结构失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (tableId: number) => deleteCodegenTables([tableId]),
    onSuccess: async () => {
      toast.success('代码生成配置已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['codegen', 'tables'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const codegenRows = tablesQuery.data?.items ?? [];
  const uniqueModules = React.useMemo(
    () => new Set(codegenRows.map((row) => row.moduleName).filter(Boolean)).size,
    [codegenRows],
  );
  const commentedTables = React.useMemo(
    () => codegenRows.filter((row) => Boolean(row.tableComment?.trim())).length,
    [codegenRows],
  );

  const previewFiles: CodegenPreviewFileVO[] = previewQuery.data ?? [];
  const activeFile = previewFiles[activeFileIdx] ?? previewFiles[0];

  const columns: DataTableColumn<SysCodegenTableVO>[] = [
    { key: 'tableName', title: '表名', render: (row) => <span className="font-mono text-xs font-medium">{row.tableName}</span> },
    { key: 'tableComment', title: '表描述', render: (row) => <span>{row.tableComment || '-'}</span> },
    { key: 'className', title: '实体类名', render: (row) => <span className="font-mono text-xs">{row.className}</span> },
    { key: 'moduleName', title: '模块 / 业务', render: (row) => <Badge tone="info">{row.moduleName}/{row.businessName}</Badge> },
    { key: 'updateTime', title: '更新时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.updateTime || row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 170,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => { setPreviewTable(row); setActiveFileIdx(0); }}>
            <IconCode className="size-3.5" />
            预览
          </Button>
          <Button size="icon-xs" variant="ghost" title="同步表结构" onClick={() => syncMutation.mutate(row.tableId)}>
            <IconRefresh className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget(row)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const dbColumns: DataTableColumn<DbTableVO>[] = [
    { key: 'tableName', title: '数据库表名', render: (row) => <span className="font-mono text-xs font-medium">{row.tableName}</span> },
    { key: 'tableComment', title: '注释', render: (row) => <span className="text-xs text-muted-foreground">{row.tableComment || '-'}</span> },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="代码生成引擎"
        subtitle="从数据库表结构自动生成前后端分层代码、在线预览源码并同步最新字段变更"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void tablesQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => { setSelectedDbTables([]); setImportOpen(true); }}>
              <IconDatabaseImport className="size-3.5" />
              导入数据库表
            </Button>
          </>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
            placeholder="搜索已导入表名…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <KpiBoard
          items={[
            { id: 'total', label: '已纳管数据表', value: tablesQuery.data?.total ?? codegenRows.length, tone: 'info' },
            { id: 'modules', label: '当前页业务模块', value: uniqueModules, tone: 'success' },
            { id: 'commented', label: '含完整表描述', value: commentedTables, tone: 'default' },
            { id: 'preview', label: '最近预览文件数', value: previewFiles.length, tone: 'warning' },
          ]}
        />
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={codegenRows}
          rowKey={(row) => row.tableId}
          loading={tablesQuery.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={tablesQuery.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
        />
      </div>

      <Dialog open={importOpen} onOpenChange={setImportOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader><DialogTitle>从数据库导入表结构</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <Input
              value={dbKeyword}
              onChange={(e) => setDbKeyword(e.target.value)}
              placeholder="输入表名过滤…"
            />
            <DataTablePro
              tableContainerClassName="max-h-72"
              columns={dbColumns}
              data={dbTablesQuery.data?.items ?? []}
              rowKey={(row) => row.tableName}
              loading={dbTablesQuery.isLoading}
              selectedKeys={selectedDbTables}
              onSelectedKeysChange={setSelectedDbTables}
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setImportOpen(false)}>取消</Button>
            <Button
              disabled={selectedDbTables.length === 0 || importMutation.isPending}
              onClick={() => importMutation.mutate()}
            >
              确认导入 ({selectedDbTables.length})
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <DetailDrawer
        open={Boolean(previewTable)}
        onOpenChange={(open) => { if (!open) setPreviewTable(null); }}
        title={`生成代码预览 - ${previewTable?.tableName || ''}`}
        description={`${previewTable?.packageName || ''} · ${previewTable?.className || ''}`}
        size="xl"
        headerExtra={
          activeFile ? (
            <Button
              size="xs"
              variant="outline"
              onClick={async () => {
                const ok = await copyToClipboard(activeFile.content);
                if (ok) {
                  toast.success('已复制当前文件源码');
                } else {
                  toast.error('复制源码失败');
                }
              }}
            >
              <IconCopy className="size-3.5" />
              复制代码
            </Button>
          ) : null
        }
      >
        <div className="grid h-full min-h-[420px] grid-cols-1 gap-3 md:grid-cols-[220px_minmax(0,1fr)]">
          <div className="space-y-1 overflow-y-auto rounded-[6px] border border-border p-2">
            {previewFiles.map((file, idx) => (
              <button
                key={file.filePath}
                type="button"
                onClick={() => setActiveFileIdx(idx)}
                className={cn(
                  'w-full cursor-pointer truncate rounded-[5px] px-2 py-1.5 text-left font-mono text-xs transition-colors',
                  idx === activeFileIdx ? 'bg-primary/10 font-medium text-primary' : 'hover:bg-muted',
                )}
                title={file.filePath}
              >
                {file.filePath.split('/').pop()}
              </button>
            ))}
          </div>
          <pre className="overflow-auto rounded-[6px] border border-border bg-slate-950 p-3 font-mono text-xs leading-relaxed text-slate-100">
            <code>{activeFile?.content || '正在生成预览…'}</code>
          </pre>
        </div>
      </DetailDrawer>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title="删除代码生成配置"
        description={`确定移除表「${deleteTarget?.tableName ?? ''}」的代码生成配置吗？该操作不会删除数据库物理表。`}
        destructive
        confirmLabel="确认移除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.tableId);
        }}
      />
    </div>
  );
}
