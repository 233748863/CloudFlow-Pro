import * as React from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import {
  IconAlertCircle,
  IconCheck,
  IconDownload,
  IconFileSpreadsheet,
  IconLoader2,
  IconUpload,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { http } from '@/services/http';
import { getErrorMessage } from '@/utils/errorMessage';

export interface ImportBizTypeOption {
  bizType: string;
  bizName?: string;
  servicePrefix?: string;
}

export interface ImportTaskDetailVO {
  taskId: number;
  taskNo?: string;
  bizType?: string;
  fileName?: string;
  status?: string;
  totalRows?: number;
  validRows?: number;
  invalidRows?: number;
  successRows?: number;
  failRows?: number;
  errorMessage?: string;
}

export interface ImportTaskModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  /** 业务服务前缀，默认 /oa，可传 /hr /crm /auth */
  servicePrefix?: string;
  /** 固定业务类型（不传则允许用户下拉选择） */
  defaultBizType?: string;
  onCompleted?: () => void;
}

export function ImportTaskModal({
  open,
  onOpenChange,
  servicePrefix = '/oa',
  defaultBizType,
  onCompleted,
}: ImportTaskModalProps) {
  const fileRef = React.useRef<HTMLInputElement>(null);
  const [bizType, setBizType] = React.useState(defaultBizType || '');
  const [selectedFile, setSelectedFile] = React.useState<File | null>(null);
  const [taskId, setTaskId] = React.useState<number | null>(null);

  React.useEffect(() => {
    if (open) {
      setBizType(defaultBizType || '');
      setSelectedFile(null);
      setTaskId(null);
    }
  }, [open, defaultBizType]);

  const typesQuery = useQuery({
    queryKey: ['import-modal', 'types', servicePrefix],
    queryFn: async () => {
      const raw = await http.get<ImportBizTypeOption[] | Record<string, string>>(
        `${servicePrefix}/system/import/types`,
        { silent: true },
      );
      if (Array.isArray(raw)) return raw;
      if (raw && typeof raw === 'object') {
        return Object.entries(raw).map(([k, v]) => ({ bizType: k, bizName: String(v) }));
      }
      return [];
    },
    enabled: open && !defaultBizType,
  });

  const activeBizType = defaultBizType || bizType || typesQuery.data?.[0]?.bizType || '';

  const taskQuery = useQuery({
    queryKey: ['import-modal', 'task', servicePrefix, taskId],
    queryFn: () => http.get<ImportTaskDetailVO>(`${servicePrefix}/system/import/${taskId}`),
    enabled: open && taskId !== null,
    refetchInterval: (query) => {
      const st = (query.state.data?.status || '').toUpperCase();
      if (['VALIDATING', 'EXECUTING', 'RUNNING', 'PENDING'].includes(st)) {
        return 1500;
      }
      return false;
    },
  });

  const uploadAndValidateMutation = useMutation({
    mutationFn: async () => {
      if (!activeBizType) throw new Error('请先选择业务导入类型');
      if (!selectedFile) throw new Error('请先选择 Excel 文件');
      const formData = new FormData();
      formData.append('file', selectedFile);
      const uploaded = await http.post<ImportTaskDetailVO>(
        `${servicePrefix}/system/import/${encodeURIComponent(activeBizType)}/upload`,
        formData,
        { headers: { 'Content-Type': 'multipart/form-data' } },
      );
      const createdId = uploaded.taskId;
      if (createdId) {
        await http.post(`${servicePrefix}/system/import/${createdId}/validate`);
      }
      return uploaded;
    },
    onSuccess: (res) => {
      setTaskId(res.taskId);
      toast.success('文件已上传并触发校验');
    },
    onError: (err) => toast.error(getErrorMessage(err, '上传或校验失败')),
  });

  const executeMutation = useMutation({
    mutationFn: async () => {
      if (!taskId) throw new Error('未找到可执行的导入任务');
      return http.post<ImportTaskDetailVO>(`${servicePrefix}/system/import/${taskId}/execute`);
    },
    onSuccess: () => {
      toast.success('已开始正式导入');
      void taskQuery.refetch();
      onCompleted?.();
    },
    onError: (err) => toast.error(getErrorMessage(err, '执行导入失败')),
  });

  const handleDownloadTemplate = () => {
    if (!activeBizType) {
      toast.error('请先选择业务类型');
      return;
    }
    window.open(
      `/api${servicePrefix}/system/import/${encodeURIComponent(activeBizType)}/template`,
      '_blank',
    );
  };

  const handleDownloadErrors = () => {
    if (!taskId) return;
    window.open(`/api${servicePrefix}/system/import/${taskId}/errors/file`, '_blank');
  };

  const task = taskQuery.data;
  const statusUpper = (task?.status || '').toUpperCase();
  const canExecute = Boolean(taskId && ['VALIDATED', 'PARTIAL_VALID', 'READY'].includes(statusUpper));
  const isFinished = ['SUCCESS', 'COMPLETED', 'PARTIAL_SUCCESS'].includes(statusUpper);
  const hasErrors = (task?.invalidRows ?? 0) > 0 || (task?.failRows ?? 0) > 0;

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[560px]">
        <DialogHeader>
          <DialogTitle>批量数据导入向导</DialogTitle>
          <DialogDescription>
            下载标准模板并填报数据，上传校验通过后一键入库，失败行支持直接下载修正。
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-4 px-5 py-4 text-xs">
          {!defaultBizType ? (
            <div className="space-y-1">
              <label className="font-medium text-foreground">业务数据类型 *</label>
              <Select value={activeBizType} onValueChange={(v) => setBizType(String(v ?? ''))}>
                <SelectTrigger>
                  <SelectValue placeholder="请选择导入业务类型" />
                </SelectTrigger>
                <SelectContent>
                  {(typesQuery.data ?? []).map((opt) => (
                    <SelectItem key={opt.bizType} value={opt.bizType}>
                      {opt.bizName ? `${opt.bizName} (${opt.bizType})` : opt.bizType}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          ) : null}

          <div className="flex items-center justify-between rounded-[8px] border border-border bg-muted/25 px-3 py-2.5">
            <div className="flex items-center gap-2">
              <IconFileSpreadsheet className="size-4 text-primary" />
              <div>
                <div className="font-medium text-foreground">步骤 1：下载标准 Excel 模板</div>
                <div className="text-[11px] text-muted-foreground">请勿修改模板首行列头名称</div>
              </div>
            </div>
            <Button type="button" size="xs" variant="outline" onClick={handleDownloadTemplate}>
              <IconDownload className="size-3.5" />
              下载模板
            </Button>
          </div>

          <div className="space-y-2 rounded-[8px] border border-dashed border-border bg-muted/15 p-4">
            <input
              ref={fileRef}
              type="file"
              accept=".xlsx,.xls,.csv"
              className="hidden"
              onChange={(e) => setSelectedFile(e.target.files?.[0] ?? null)}
            />
            <div className="flex items-center justify-between gap-2">
              <div className="min-w-0">
                <div className="font-medium text-foreground">步骤 2：上传数据文件并校验</div>
                <div className="truncate text-[11px] text-muted-foreground">
                  {selectedFile ? `已选择：${selectedFile.name}` : '支持 .xlsx / .xls / .csv 格式'}
                </div>
              </div>
              <div className="flex shrink-0 items-center gap-2">
                <Button
                  type="button"
                  size="xs"
                  variant="outline"
                  onClick={() => fileRef.current?.click()}
                >
                  选择文件
                </Button>
                <Button
                  type="button"
                  size="xs"
                  disabled={!selectedFile || !activeBizType || uploadAndValidateMutation.isPending}
                  onClick={() => uploadAndValidateMutation.mutate()}
                >
                  {uploadAndValidateMutation.isPending ? (
                    <IconLoader2 className="size-3.5 animate-spin" />
                  ) : (
                    <IconUpload className="size-3.5" />
                  )}
                  上传并校验
                </Button>
              </div>
            </div>
          </div>

          {task ? (
            <div className="space-y-2 rounded-[8px] border border-border bg-card p-3">
              <div className="flex items-center justify-between">
                <span className="font-medium text-foreground">
                  任务状态：{task.taskNo || `#${task.taskId}`}
                </span>
                <Badge
                  tone={isFinished ? 'success' : statusUpper === 'FAILED' ? 'danger' : 'info'}
                  dot
                >
                  {task.status || '处理中'}
                </Badge>
              </div>
              <div className="grid grid-cols-4 gap-2 text-center">
                <div className="rounded bg-muted/30 p-2">
                  <div className="text-[11px] text-muted-foreground">总行数</div>
                  <div className="mt-0.5 text-sm font-semibold tabular-nums">{task.totalRows ?? 0}</div>
                </div>
                <div className="rounded bg-muted/30 p-2">
                  <div className="text-[11px] text-muted-foreground">有效行</div>
                  <div className="mt-0.5 text-sm font-semibold tabular-nums text-emerald-600">
                    {task.validRows ?? task.successRows ?? 0}
                  </div>
                </div>
                <div className="rounded bg-muted/30 p-2">
                  <div className="text-[11px] text-muted-foreground">失败/异常</div>
                  <div className="mt-0.5 text-sm font-semibold tabular-nums text-destructive">
                    {task.failRows ?? task.invalidRows ?? 0}
                  </div>
                </div>
                <div className="rounded bg-muted/30 p-2">
                  <div className="text-[11px] text-muted-foreground">已入库</div>
                  <div className="mt-0.5 text-sm font-semibold tabular-nums text-primary">
                    {task.successRows ?? 0}
                  </div>
                </div>
              </div>
              {task.errorMessage ? (
                <div className="flex items-start gap-1.5 rounded bg-destructive/10 px-2.5 py-2 text-destructive">
                  <IconAlertCircle className="mt-0.5 size-3.5 shrink-0" />
                  <span>{task.errorMessage}</span>
                </div>
              ) : null}
              {hasErrors ? (
                <div className="flex justify-end">
                  <Button type="button" size="xs" variant="outline" onClick={handleDownloadErrors}>
                    <IconDownload className="size-3.5" />
                    下载错误行明细 Excel
                  </Button>
                </div>
              ) : null}
            </div>
          ) : null}
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            关闭
          </Button>
          {canExecute ? (
            <Button
              type="button"
              disabled={executeMutation.isPending}
              onClick={() => executeMutation.mutate()}
            >
              <IconCheck className="size-3.5" />
              确认正式导入
            </Button>
          ) : null}
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
