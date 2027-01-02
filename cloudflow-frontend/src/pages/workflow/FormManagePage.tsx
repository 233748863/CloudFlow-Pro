import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSearchParams } from 'react-router-dom';
import {
  IconCopy,
  IconDatabase,
  IconEdit,
  IconHistory,
  IconPlus,
  IconSearch,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  cloneForm,
  createForm,
  deleteForm,
  getFormDetail,
  getFormStats,
  listForms,
  updateForm,
} from '@/services/workflow';
import type { FormItemVO, FormSchemaDsl } from '@/services/workflow/types';
import { createEmptyFormSchema } from './_components/forms/formPalette';
import { FormDndDesigner } from './_components/forms/FormDndDesigner';
import { FormDataLedgerSheet } from './_components/forms/FormDataLedgerSheet';
import { FormVersionDiffDrawer } from './_components/forms/FormVersionDiffDrawer';

export default function FormManagePage() {
  const { hasPermission } = useAuth();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const designParam = searchParams.get('design');

  const canEdit = hasPermission('workflow:form:edit');
  const canPublish = hasPermission('workflow:form:publish');
  const canRemove = hasPermission('workflow:form:remove');
  const canViewLedger = hasPermission('workflow:form:data:view');
  const canExportLedger = hasPermission('workflow:form:data:export');

  const [keyword, setKeyword] = React.useState('');
  const [status, setStatus] = React.useState<string>('ALL');
  const [pageNum, setPageNum] = React.useState(1);

  const [designing, setDesigning] = React.useState<{
    formId?: string;
    formName: string;
    formKey: string;
    schema: FormSchemaDsl;
  } | null>(null);

  const [ledgerTarget, setLedgerTarget] = React.useState<FormItemVO | null>(null);
  const [versionTarget, setVersionTarget] = React.useState<FormItemVO | null>(null);
  const [deleteTarget, setDeleteTarget] = React.useState<FormItemVO | null>(null);

  const statsQuery = useQuery({
    queryKey: ['workflow', 'forms', 'stats'],
    queryFn: getFormStats,
  });

  const listQuery = useQuery({
    queryKey: ['workflow', 'forms', 'list', keyword, status, pageNum],
    queryFn: () =>
      listForms({
        keyword: keyword.trim() || undefined,
        status: status === 'ALL' ? undefined : status,
        pageNum,
        pageSize: 20,
      }),
  });

  // 支持从设计器直达编辑指定表单
  React.useEffect(() => {
    if (!designParam) return;
    void getFormDetail(designParam)
      .then((detail) => {
        setDesigning({
          formId: detail.meta.formId,
          formName: detail.meta.formName,
          formKey: detail.meta.formKey,
          schema: detail.schema ?? createEmptyFormSchema(),
        });
      })
      .catch(() => {});
  }, [designParam]);

  const saveMutation = useMutation({
    mutationFn: (payload: { formId?: string; formName: string; formKey: string; schema: FormSchemaDsl; changeLog: string }) =>
      payload.formId
        ? updateForm(payload.formId, {
            formName: payload.formName,
            formKey: payload.formKey,
            schema: payload.schema,
            changeLog: payload.changeLog || '更新表单结构',
            status: 'PUBLISHED',
          })
        : createForm({
            formName: payload.formName,
            formKey: payload.formKey || `form_${Date.now().toString(36)}`,
            schema: payload.schema,
            changeLog: payload.changeLog || '初始化表单',
            status: 'PUBLISHED',
          }),
    onSuccess: (saved) => {
      toast.success(`表单「${saved.meta.formName}」已保存（v${saved.meta.latestVersionNo ?? 1}）`);
      setDesigning(null);
      if (designParam) setSearchParams({}, { replace: true });
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'forms'] });
    },
  });

  const cloneMutation = useMutation({
    mutationFn: (form: FormItemVO) =>
      cloneForm(form.formId, { formName: `${form.formName}(副本)`, formKey: `${form.formKey}_${Date.now().toString(36).slice(-4)}` }),
    onSuccess: (cloned) => {
      toast.success(`已克隆表单「${cloned.meta.formName}」`);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'forms'] });
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (formId: string) => deleteForm(formId),
    onSuccess: () => {
      toast.success('表单已删除');
      setDeleteTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'forms'] });
    },
  });

  const openDesignerForForm = async (form: FormItemVO) => {
    const detail = await getFormDetail(form.formId);
    setDesigning({
      formId: detail.meta.formId,
      formName: detail.meta.formName,
      formKey: detail.meta.formKey,
      schema: detail.schema ?? createEmptyFormSchema(),
    });
  };

  if (designing) {
    return (
      <FormDndDesigner
        formId={designing.formId}
        formName={designing.formName}
        formKey={designing.formKey}
        schema={designing.schema}
        saving={saveMutation.isPending}
        onBack={() => {
          setDesigning(null);
          if (designParam) setSearchParams({}, { replace: true });
        }}
        onSave={(payload) => saveMutation.mutate({ formId: designing.formId, ...payload })}
      />
    );
  }

  const stats = statsQuery.data;
  const columns: CrmTableColumn<FormItemVO>[] = [
    {
      key: 'formName',
      title: '表单名称 / 编码',
      render: (row) => (
        <div>
          <div className="font-medium text-foreground">{row.formName}</div>
          <div className="font-mono text-[11px] text-muted-foreground">{row.formKey}</div>
        </div>
      ),
    },
    {
      key: 'version',
      title: '最新版本',
      width: 100,
      render: (row) => (
        <Badge tone="neutral" className="font-mono text-[11px]">
          v{row.latestVersionNo ?? 1}
        </Badge>
      ),
    },
    {
      key: 'refs',
      title: '流程引用 / 提交数',
      width: 150,
      render: (row) => (
        <div className="font-mono text-xs text-muted-foreground">
          引用 <span className="text-foreground">{row.processRefCount}</span> · 提交{' '}
          <span className="text-foreground">{row.submissionCount}</span>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => (
        <Badge tone="neutral"
          className={
            row.status === 'PUBLISHED'
              ? 'h-5 bg-emerald-500/12 text-[10px] text-emerald-700 dark:text-emerald-400'
              : 'h-5 text-[10px]'
          }
        >
          {row.status === 'PUBLISHED' ? '已发布' : '草稿'}
        </Badge>
      ),
    },
    {
      key: 'updateTime',
      title: '更新时间',
      width: 150,
      render: (row) => <span className="font-mono text-xs text-muted-foreground">{row.updateTime?.slice(0, 16) ?? '-'}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 240,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          {canEdit ? (
            <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs text-primary" onClick={() => void openDesignerForForm(row)}>
              <IconEdit className="mr-1 size-3.5" />
              设计
            </Button>
          ) : null}
          {canViewLedger ? (
            <Button type="button" variant="ghost" size="sm" className="h-7 px-2 text-xs" onClick={() => setLedgerTarget(row)}>
              <IconDatabase className="mr-1 size-3.5" />
              数据台账
            </Button>
          ) : null}
          <Button type="button" variant="ghost" size="icon" className="size-7" title="版本历史" onClick={() => setVersionTarget(row)}>
            <IconHistory className="size-3.5" />
          </Button>
          {canEdit ? (
            <Button type="button" variant="ghost" size="icon" className="size-7" title="一键克隆" onClick={() => cloneMutation.mutate(row)}>
              <IconCopy className="size-3.5" />
            </Button>
          ) : null}
          {canRemove ? (
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className="size-7 text-muted-foreground hover:text-destructive"
              title="删除"
              onClick={() => setDeleteTarget(row)}
            >
              <IconTrash className="size-3.5" />
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="低代码表单"
        subtitle="支持 42 类标准控件、布局容器嵌套、数据联动、子表 Excel 粘贴导入、版本差异回滚与独立表单数据台账"
        actions={
          canEdit ? (
            <Button
              type="button"
              size="sm"
              onClick={() =>
                setDesigning({
                  formName: '新建审批表单',
                  formKey: `form_${Date.now().toString(36)}`,
                  schema: createEmptyFormSchema(),
                })
              }
            >
              <IconPlus className="mr-1.5 size-3.5" />
              新建表单
            </Button>
          ) : null
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-4 p-4">
        <KpiBoard
        items={[
          { id: 'total', label: '表单资产总数', value: stats?.totalCount ?? 0, tone: 'info' },
          { id: 'pub', label: '已发布表单', value: stats?.publishedCount ?? 0, tone: 'success' },
          { id: 'draft', label: '编辑中草稿', value: stats?.draftCount ?? 0, tone: 'warning' },
          { id: 'ref', label: '被流程引用数', value: stats?.referencedCount ?? 0, tone: 'default' },
        ]}
      />

      <div className="flex flex-wrap items-center gap-2.5">
        <div className="relative w-64">
          <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground" />
          <Input
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value);
              setPageNum(1);
            }}
            placeholder="搜索表单名称或编码…"
            className="h-8 pl-8 text-xs"
          />
        </div>
        <Select
          value={status}
          onValueChange={(v) => {
            setStatus(v);
            setPageNum(1);
          }}
        >
          <SelectTrigger className="h-8 w-36 text-xs">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">全部状态</SelectItem>
            <SelectItem value="PUBLISHED">已发布</SelectItem>
            <SelectItem value="DRAFT">草稿</SelectItem>
          </SelectContent>
        </Select>
      </div>

      <CrmTable
        columns={columns}
        data={listQuery.data?.items ?? []}
        loading={listQuery.isLoading}
        rowKey={(r) => r.formId}
        onRowClick={(r) => canEdit && void openDesignerForForm(r)}
        emptyState={<div className="py-8 text-center text-xs text-muted-foreground">暂无低代码表单</div>}
      />

      {(listQuery.data?.total ?? 0) > 20 ? (
        <div className="flex justify-end">
          <Pagination
            pageNum={pageNum}
            pageSize={20}
            total={listQuery.data?.total ?? 0}
            onPageChange={setPageNum}
          />
        </div>
      ) : null}
      </div>

      <FormDataLedgerSheet
        open={Boolean(ledgerTarget)}
        onOpenChange={(o) => !o && setLedgerTarget(null)}
        formId={ledgerTarget?.formId ?? null}
        formName={ledgerTarget?.formName}
        canExport={canExportLedger}
      />

      <FormVersionDiffDrawer
        open={Boolean(versionTarget)}
        onOpenChange={(o) => !o && setVersionTarget(null)}
        formId={versionTarget?.formId ?? null}
        formName={versionTarget?.formName}
        canPublish={canPublish}
      />

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(o) => !o && setDeleteTarget(null)}
        title="删除低代码表单"
        description={`确定删除表单「${deleteTarget?.formName ?? ''}」吗？`}
        alertMessage="若该表单正被运行中的审批流程引用，服务端将自动安全拦截禁止删除。"
        destructive
        confirmLabel="确认删除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.formId);
        }}
      />
    </div>
  );
}
