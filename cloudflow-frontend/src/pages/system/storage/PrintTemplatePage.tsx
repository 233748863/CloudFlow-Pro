import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconEdit, IconEye, IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PrintPreviewModal } from '@/components/patterns/print-preview/PrintPreviewModal';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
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

interface PrintTemplateFormState {
  templateId?: number;
  version?: number;
  templateCode: string;
  templateName: string;
  bizType: string;
  templateFormat: string;
  outputFormat: string;
  templateContent: string;
  status: string;
  remark: string;
}

const DEFAULT_FORM: PrintTemplateFormState = {
  templateCode: '',
  templateName: '',
  bizType: 'CONTRACT',
  templateFormat: 'HTML',
  outputFormat: 'PDF',
  templateContent: '<html><body><h1>${title}</h1><p>编号：${code}</p></body></html>',
  status: '0',
  remark: '',
};

const BIZ_TYPE_OPTIONS = [
  'CONTRACT',
  'EXPENSE_CLAIM',
  'PAYMENT_REQUEST',
  'PURCHASE_REQUEST',
  'BUSINESS_TRIP',
  'CRM_QUOTE',
  'CRM_RECEIVABLE',
  'HR_PAYSLIP',
  'HR_CERTIFICATE',
];

export default function PrintTemplatePage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('templates');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [isEdit, setIsEdit] = React.useState(false);
  const [form, setForm] = React.useState<PrintTemplateFormState>(DEFAULT_FORM);
  const [previewTarget, setPreviewTarget] = React.useState<SysPrintTemplateVO | null>(null);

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
    mutationFn: () => {
      if (!form.templateCode.trim() || !form.templateName.trim()) {
        throw new Error('请填写模板编码与名称');
      }
      return savePrintTemplate(
        {
          templateId: isEdit ? form.templateId : undefined,
          version: isEdit ? (form.version ?? 0) : 0,
          templateCode: form.templateCode.trim(),
          templateName: form.templateName.trim(),
          bizType: form.bizType,
          templateFormat: form.templateFormat,
          outputFormat: form.outputFormat,
          templateContent: form.templateContent,
          status: form.status,
          remark: form.remark.trim() || undefined,
        },
        isEdit,
      );
    },
    onSuccess: async () => {
      toast.success(isEdit ? '打印模板已更新' : '打印模板已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['print', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存打印模板失败')),
  });

  const [deleteTarget, setDeleteTarget] = React.useState<SysPrintTemplateVO | null>(null);

  const deleteMutation = useMutation({
    mutationFn: (row: SysPrintTemplateVO) => deletePrintTemplate(row.templateId, row.version ?? 0),
    onSuccess: async () => {
      toast.success('打印模板已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['print', 'templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const openCreate = () => {
    setIsEdit(false);
    setForm(DEFAULT_FORM);
    setDialogOpen(true);
  };

  const openEdit = (row: SysPrintTemplateVO) => {
    setIsEdit(true);
    setForm({
      templateId: row.templateId,
      version: row.version ?? 0,
      templateCode: row.templateCode,
      templateName: row.templateName,
      bizType: row.bizType,
      templateFormat: row.templateFormat || 'HTML',
      outputFormat: row.outputFormat || 'PDF',
      templateContent: row.templateContent || '',
      status: row.status || '0',
      remark: row.remark || '',
    });
    setDialogOpen(true);
  };

  const templateColumns: DataTableColumn<SysPrintTemplateVO>[] = [
    { key: 'templateCode', title: '编码', render: (row) => <span className="font-mono text-xs">{row.templateCode}</span> },
    { key: 'templateName', title: '模板名称', render: (row) => <span className="font-medium">{row.templateName}</span> },
    { key: 'bizType', title: '业务类型', width: 120, render: (row) => <Badge tone="info">{labelOf(row.bizType, OA_BIZ_TYPE_LABELS)}</Badge> },
    { key: 'format', title: '格式', width: 120, render: (row) => <Badge tone="neutral">{row.templateFormat} → {row.outputFormat}</Badge> },
    { key: 'status', title: '状态', width: 85, render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '启用' : '停用'}</Badge> },
    {
      key: 'actions',
      title: '操作',
      width: 165,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => setPreviewTarget(row)}>
            <IconEye className="size-3.5" />
            预览
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEdit(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget(row)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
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
        subtitle="维护合同、报销、审批单据的 HTML/PDF 打印模板并留存历史打印审计记录"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['print'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={openCreate}>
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
        <DialogContent className="max-w-2xl">
          <DialogHeader><DialogTitle>{isEdit ? '编辑打印模板' : '新建打印模板'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板编码 *</label>
              <Input value={form.templateCode} disabled={isEdit} onChange={(e) => setForm((p) => ({ ...p, templateCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板名称 *</label>
              <Input value={form.templateName} onChange={(e) => setForm((p) => ({ ...p, templateName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">业务类型</label>
              <Select value={form.bizType} onValueChange={(v) => setForm((p) => ({ ...p, bizType: String(v ?? 'CONTRACT') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  {BIZ_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt} value={opt}>{labelOf(opt, OA_BIZ_TYPE_LABELS)}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">状态</label>
              <Select value={form.status} onValueChange={(v) => setForm((p) => ({ ...p, status: String(v ?? '0') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="0">启用</SelectItem>
                  <SelectItem value="1">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">模板格式</label>
              <Select value={form.templateFormat} onValueChange={(v) => setForm((p) => ({ ...p, templateFormat: String(v ?? 'HTML') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="HTML">HTML</SelectItem>
                  <SelectItem value="FREEMARKER">FREEMARKER</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">输出格式</label>
              <Select value={form.outputFormat} onValueChange={(v) => setForm((p) => ({ ...p, outputFormat: String(v ?? 'PDF') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="PDF">PDF</SelectItem>
                  <SelectItem value="HTML">HTML</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">HTML 模板内容</label>
              <Textarea rows={8} className="font-mono text-xs" value={form.templateContent} onChange={(e) => setForm((p) => ({ ...p, templateContent: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">备注</label>
              <Input value={form.remark} onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {previewTarget ? (
        <PrintPreviewModal
          open={Boolean(previewTarget)}
          onOpenChange={(open) => { if (!open) setPreviewTarget(null); }}
          bizType={previewTarget.bizType}
          templateId={previewTarget.templateId}
          title={`模板预览：${previewTarget.templateName}`}
        />
      ) : null}

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title="删除打印模板"
        description={`确定删除打印模板「${deleteTarget?.templateName ?? ''}（${deleteTarget?.templateCode ?? ''}）」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget);
        }}
      />
    </div>
  );
}
