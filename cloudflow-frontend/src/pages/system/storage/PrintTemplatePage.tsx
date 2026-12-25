import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  deletePrintTemplate,
  getPrintRecordPage,
  getPrintTemplatePage,
  savePrintTemplate,
  type SysPrintRecordVO,
  type SysPrintTemplateVO,
} from '@/services/system/storage';
import { getErrorMessage } from '@/utils/errorMessage';
import { OA_BIZ_TYPE_LABELS, labelOf } from '@/lib/enum-labels';

export default function PrintTemplatePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('templates');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [form, setForm] = React.useState({
    templateCode: '',
    templateName: '',
    bizType: 'CONTRACT',
    templateFormat: 'HTML',
    outputFormat: 'PDF',
    templateContent: '<html><body><h1>${title}</h1></body></html>',
    status: '0',
  });

  const templatesQuery = useQuery({
    queryKey: ['print', 'templates', pageNum, pageSize, keyword],
    queryFn: () => getPrintTemplatePage({ pageNum, pageSize, templateName: keyword.trim() || undefined }),
    enabled: activeTab === 'templates',
  });

  const recordsQuery = useQuery({
    queryKey: ['print', 'records', pageNum, pageSize],
    queryFn: () => getPrintRecordPage({ pageNum, pageSize }),
    enabled: activeTab === 'records',
  });

  const saveMutation = useMutation({
    mutationFn: () => savePrintTemplate(form, false),
    onSuccess: async () => {
      toast.success('打印模板已保存');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['print', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存打印模板失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (row: SysPrintTemplateVO) => deletePrintTemplate(row.templateId, row.version ?? 0),
    onSuccess: async () => {
      toast.success('打印模板已删除');
      await queryClient.invalidateQueries({ queryKey: ['print', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const templateColumns: DataTableColumn<SysPrintTemplateVO>[] = [
    { key: 'templateCode', title: '编码', render: (row) => <span className="font-mono text-xs">{row.templateCode}</span> },
    { key: 'templateName', title: '模板名称', render: (row) => <span className="font-medium">{row.templateName}</span> },
    { key: 'bizType', title: '业务类型', width: 110, render: (row) => <Badge tone="info">{labelOf(row.bizType, OA_BIZ_TYPE_LABELS)}</Badge> },
    { key: 'format', title: '格式', width: 110, render: (row) => <Badge tone="neutral">{row.templateFormat} → {row.outputFormat}</Badge> },
    { key: 'status', title: '状态', width: 85, render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '启用' : '停用'}</Badge> },
    {
      key: 'actions',
      title: '操作',
      width: 80,
      align: 'right',
      render: (row) => (
        <Button size="icon-xs" variant="ghost" onClick={() => deleteMutation.mutate(row)}>
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  const recordColumns: DataTableColumn<SysPrintRecordVO>[] = [
    { key: 'templateName', title: '模板', render: (row) => <span className="font-medium">{row.templateName || '-'}</span> },
    { key: 'bizType', title: '业务单据', render: (row) => <span className="text-xs">{labelOf(row.bizType, OA_BIZ_TYPE_LABELS)} #{row.bizId}</span> },
    { key: 'outputFormat', title: '输出格式', width: 90, render: (row) => <Badge tone="info">{row.outputFormat || 'PDF'}</Badge> },
    { key: 'operatorName', title: '操作人', width: 110, render: (row) => <span>{row.operatorName || '-'}</span> },
    { key: 'createTime', title: '打印时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="打印模板与记录中心"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['print'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => setDialogOpen(true)}>
              <IconPlus className="size-3.5" />
              新建模板
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="templates">打印模板</TabsTrigger>
            <TabsTrigger value="records">打印审计记录</TabsTrigger>
          </TabsList>

          <TabsContent value="templates" className="flex min-h-0 flex-1 flex-col gap-2.5">
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索模板名称…"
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

          <TabsContent value="records" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={recordColumns}
              data={recordsQuery.data?.items ?? []}
              rowKey={(row) => row.recordId}
              loading={recordsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={recordsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader><DialogTitle>新建打印模板</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">模板编码</label>
              <Input value={form.templateCode} onChange={(e) => setForm((p) => ({ ...p, templateCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">模板名称</label>
              <Input value={form.templateName} onChange={(e) => setForm((p) => ({ ...p, templateName: e.target.value }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">业务类型</label>
              <Input value={form.bizType} onChange={(e) => setForm((p) => ({ ...p, bizType: e.target.value }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">HTML 模板内容</label>
              <Textarea rows={5} value={form.templateContent} onChange={(e) => setForm((p) => ({ ...p, templateContent: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
