import * as React from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import { IconLoader2, IconPrinter } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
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

export interface PrintTemplateOption {
  templateId?: number;
  templateCode?: string;
  templateName: string;
  templateFormat?: string;
  outputFormat?: string;
  defaultFlag?: number;
}

const getOptionValue = (tpl: PrintTemplateOption): string =>
  tpl.templateCode || (tpl.templateId != null ? String(tpl.templateId) : '');

export interface PrintPreviewModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  bizType: string;
  bizId?: number | string;
  /** 可选：直接传入模板 ID 做模板效果预览 */
  templateId?: number;
  title?: string;
}

export function PrintPreviewModal({
  open,
  onOpenChange,
  bizType,
  bizId,
  templateId: presetTemplateId,
  title = '套打预览',
}: PrintPreviewModalProps) {
  const iframeRef = React.useRef<HTMLIFrameElement>(null);
  const [selectedTemplateId, setSelectedTemplateId] = React.useState<string>(
    presetTemplateId ? String(presetTemplateId) : '',
  );
  const [renderedHtml, setRenderedHtml] = React.useState<string>('');
  const [renderedBlobUrl, setRenderedBlobUrl] = React.useState<string>('');

  React.useEffect(() => {
    return () => {
      if (renderedBlobUrl) URL.revokeObjectURL(renderedBlobUrl);
    };
  }, [renderedBlobUrl]);

  const templatesQuery = useQuery({
    queryKey: ['print-preview', 'templates', bizType, bizId],
    queryFn: () =>
      http.get<PrintTemplateOption[]>(
        `/auth/system/print/${encodeURIComponent(bizType)}/${encodeURIComponent(String(bizId ?? 0))}/templates`,
        { silent: true },
      ),
    enabled: open && !presetTemplateId && Boolean(bizType),
  });

  React.useEffect(() => {
    if (presetTemplateId) {
      setSelectedTemplateId(String(presetTemplateId));
    } else {
      setSelectedTemplateId('');
    }
    setRenderedHtml('');
    setRenderedBlobUrl((prev) => {
      if (prev) URL.revokeObjectURL(prev);
      return '';
    });
  }, [bizType, bizId, presetTemplateId]);

  React.useEffect(() => {
    if (presetTemplateId) {
      setSelectedTemplateId(String(presetTemplateId));
    } else if (templatesQuery.data?.length && !selectedTemplateId) {
      const firstValue = getOptionValue(templatesQuery.data[0]);
      if (firstValue) setSelectedTemplateId(firstValue);
    }
  }, [presetTemplateId, selectedTemplateId, templatesQuery.data]);

  const renderMutation = useMutation({
    mutationFn: async (tid: string) => {
      if (!tid) throw new Error('请选择打印模板');
      const tpl = templatesQuery.data?.find((t) => getOptionValue(t) === tid);
      const url = presetTemplateId && !bizId
        ? `/auth/system/print/templates/${tid}/preview`
        : `/auth/system/print/${encodeURIComponent(bizType)}/${encodeURIComponent(String(bizId ?? 0))}`;
      const blob = await http.post<Blob>(
        url,
        presetTemplateId && !bizId ? { variables: {} } : undefined,
        {
          params: presetTemplateId && !bizId
            ? { outputFormat: 'HTML' }
            : { templateCode: tpl?.templateCode || tid, outputFormat: 'HTML' },
          responseType: 'blob',
        },
      );
      if (blob.type.includes('pdf')) {
        return { kind: 'blob' as const, url: URL.createObjectURL(blob), html: '' };
      }
      const html = await blob.text();
      return { kind: 'html' as const, url: '', html };
    },
    onSuccess: (res) => {
      if (renderedBlobUrl) URL.revokeObjectURL(renderedBlobUrl);
      setRenderedBlobUrl(res.url);
      setRenderedHtml(res.html || '<p style="padding:24px;color:#666">模板渲染结果为空</p>');
    },
    onError: (err) => toast.error(getErrorMessage(err, '生成打印预览失败')),
  });

  React.useEffect(() => {
    if (open && selectedTemplateId) {
      renderMutation.mutate(selectedTemplateId);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, selectedTemplateId]);

  const handlePrint = () => {
    const win = iframeRef.current?.contentWindow;
    if (win) {
      win.focus();
      win.print();
    } else {
      window.print();
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[820px] max-w-[92vw]">
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
          <DialogDescription>选择套打模板实时渲染并调用浏览器打印输出</DialogDescription>
        </DialogHeader>

        <div className="space-y-3 px-5 py-3">
          {!presetTemplateId ? (
            <div className="flex items-center gap-2">
              <span className="text-xs font-medium text-muted-foreground">打印模板</span>
              <div className="w-64">
                <Select value={selectedTemplateId} onValueChange={(v) => setSelectedTemplateId(String(v ?? ''))}>
                  <SelectTrigger>
                    <SelectValue placeholder="请选择打印模板" />
                  </SelectTrigger>
                  <SelectContent>
                    {(templatesQuery.data ?? []).map((tpl) => {
                      const val = getOptionValue(tpl);
                      return (
                        <SelectItem key={val || tpl.templateName} value={val}>
                          {tpl.templateName}
                        </SelectItem>
                      );
                    })}
                  </SelectContent>
                </Select>
              </div>
              <Button
                type="button"
                size="xs"
                variant="outline"
                disabled={!selectedTemplateId || renderMutation.isPending}
                onClick={() => renderMutation.mutate(selectedTemplateId)}
              >
                重新渲染
              </Button>
            </div>
          ) : null}

          <div className="relative h-[58vh] overflow-hidden rounded-[8px] border border-border bg-white">
            {renderMutation.isPending ? (
              <div className="flex h-full items-center justify-center gap-2 text-xs text-muted-foreground">
                <IconLoader2 className="size-4 animate-spin" />
                正在渲染打印模板…
              </div>
            ) : renderedBlobUrl ? (
              <iframe
                ref={iframeRef}
                title={title}
                src={renderedBlobUrl}
                className="h-full w-full border-0"
              />
            ) : (
              <iframe
                ref={iframeRef}
                title={title}
                srcDoc={renderedHtml}
                className="h-full w-full border-0"
              />
            )}
          </div>
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            关闭
          </Button>
          <Button type="button" disabled={(!renderedHtml && !renderedBlobUrl) || renderMutation.isPending} onClick={handlePrint}>
            <IconPrinter className="size-3.5" />
            立即打印
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
