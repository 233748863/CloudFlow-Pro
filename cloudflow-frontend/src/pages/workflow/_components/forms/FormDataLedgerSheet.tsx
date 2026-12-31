import * as React from 'react';
import { useQuery } from '@tanstack/react-query';
import { IconDownload, IconSearch } from '@tabler/icons-react';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { CrmTable, type CrmTableColumn } from '@/components/ui/crm-table';
import { Pagination } from '@/components/ui/pagination';
import { toast } from '@/components/ui/toast';
import { exportFormRecordsExcel, queryFormRecords } from '@/services/workflow';
import type { FormLedgerResponseVO } from '@/services/workflow/types';
import { ApprovalDrawer, getInstanceStatusMeta } from '@/components/patterns/workflow';
import { cn } from '@/lib/utils';

type LedgerRow = FormLedgerResponseVO['items'][number];

export interface FormDataLedgerSheetProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  formId: string | null;
  formName?: string;
  canExport?: boolean;
}

export function FormDataLedgerSheet({
  open,
  onOpenChange,
  formId,
  formName,
  canExport = true,
}: FormDataLedgerSheetProps) {
  const [keyword, setKeyword] = React.useState('');
  const [status, setStatus] = React.useState<string>('ALL');
  const [pageNum, setPageNum] = React.useState(1);
  const [exporting, setExporting] = React.useState(false);
  const [selectedInstanceId, setSelectedInstanceId] = React.useState<string | null>(null);

  const ledgerQuery = useQuery({
    queryKey: ['workflow', 'form-ledger', formId, keyword, status, pageNum],
    queryFn: () =>
      queryFormRecords(formId!, {
        keyword: keyword.trim() || undefined,
        status: status === 'ALL' ? undefined : status,
        pageNum,
        pageSize: 20,
      }),
    enabled: open && Boolean(formId),
  });

  const data = ledgerQuery.data;

  const columns: CrmTableColumn<LedgerRow>[] = React.useMemo(() => {
    const base: CrmTableColumn<LedgerRow>[] = [
      {
        key: 'title',
        title: '单号 / 申请标题',
        width: 220,
        render: (row) => (
          <div>
            <div className="truncate font-medium text-foreground">{row.title}</div>
            <div className="font-mono text-[11px] text-muted-foreground">{row.processNo || row.instanceId}</div>
          </div>
        ),
      },
      {
        key: 'status',
        title: '状态',
        width: 100,
        render: (row) => {
          const meta = getInstanceStatusMeta(row.status);
          return (
            <Badge tone="neutral" className={cn('h-5 px-1.5 text-[10px]', meta.className)}>
              {meta.label}
            </Badge>
          );
        },
      },
      {
        key: 'starter',
        title: '提交人',
        width: 110,
        render: (row) => <span className="text-xs">{row.startUserName || '-'}</span>,
      },
    ];

    const dynamicCols: CrmTableColumn<LedgerRow>[] = (data?.columns ?? []).slice(0, 6).map((col) => ({
      key: `f_${col.fieldId}`,
      title: col.label,
      width: 140,
      render: (row) => {
        const val = row.values?.[col.fieldId];
        if (val === undefined || val === null || val === '') return <span className="text-muted-foreground">-</span>;
        return (
          <span className="block max-w-[160px] truncate text-xs text-foreground">
            {typeof val === 'object' ? JSON.stringify(val) : String(val)}
          </span>
        );
      },
    }));

    return [
      ...base,
      ...dynamicCols,
      {
        key: 'startTime',
        title: '提交时间',
        width: 140,
        render: (row) => <span className="font-mono text-xs text-muted-foreground">{row.startTime?.slice(5, 16) ?? '-'}</span>,
      },
    ];
  }, [data?.columns]);

  const handleExport = async () => {
    if (!formId) return;
    setExporting(true);
    try {
      await exportFormRecordsExcel(
        formId,
        { keyword: keyword.trim() || undefined, status: status === 'ALL' ? undefined : status },
        `${formName || formId}-台账导出.xlsx`,
      );
      toast.success('表单数据台账已导出（含脱敏裁剪）');
    } catch {
      toast.error('导出失败');
    } finally {
      setExporting(false);
    }
  };

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" className="flex w-full max-w-[960px] flex-col gap-0 p-0 sm:max-w-[960px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <div className="flex items-center justify-between gap-3 pr-8">
              <div>
                <SheetTitle className="text-base">{formName || data?.formName || '表单数据台账'}</SheetTitle>
                <SheetDescription className="text-xs">
                  动态展示该表单的全部提交记录，点击任意行原地打开关联审批详情，支持脱敏导出 Excel
                </SheetDescription>
              </div>
              {canExport ? (
                <Button type="button" size="sm" variant="outline" disabled={exporting} onClick={() => void handleExport()}>
                  <IconDownload className="mr-1.5 size-3.5" />
                  {exporting ? '导出中…' : '导出 Excel'}
                </Button>
              ) : null}
            </div>
          </SheetHeader>

          <div className="flex flex-1 flex-col gap-3 overflow-y-auto p-6">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-64">
                <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground" />
                <Input
                  value={keyword}
                  onChange={(e) => {
                    setKeyword(e.target.value);
                    setPageNum(1);
                  }}
                  placeholder="搜索单号、标题或提交人…"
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
                  <SelectItem value="RUNNING">审批中</SelectItem>
                  <SelectItem value="PASSED">已通过</SelectItem>
                  <SelectItem value="REJECTED">已驳回</SelectItem>
                  <SelectItem value="WITHDRAWN">已撤回</SelectItem>
                </SelectContent>
              </Select>
            </div>

            <CrmTable
              columns={columns}
              data={data?.items ?? []}
              loading={ledgerQuery.isLoading}
              rowKey={(r) => r.instanceId}
              onRowClick={(row) => setSelectedInstanceId(row.instanceId)}
              emptyState={<div className="py-8 text-center text-xs text-muted-foreground">暂无表单提交记录</div>}
            />

            {(data?.total ?? 0) > 20 ? (
              <div className="flex justify-end">
                <Pagination pageNum={pageNum} pageSize={20} total={data?.total ?? 0} onPageChange={setPageNum} />
              </div>
            ) : null}
          </div>
        </SheetContent>
      </Sheet>

      <ApprovalDrawer
        open={Boolean(selectedInstanceId)}
        onOpenChange={(o) => !o && setSelectedInstanceId(null)}
        instanceId={selectedInstanceId}
      />
    </>
  );
}
