import * as React from 'react';
import {
  IconDownload,
  IconEye,
  IconFile,
  IconLoader2,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { toast } from '@/components/ui/toast';
import { http } from '@/services/http';
import { getErrorMessage } from '@/utils/errorMessage';

export interface UploadedFileItem {
  fileId: number;
  fileName: string;
  fileSize?: number;
  fileType?: string;
  url?: string;
}

export interface UnifiedFileUploaderProps {
  value?: UploadedFileItem[];
  onChange?: (files: UploadedFileItem[]) => void;
  multiple?: boolean;
  maxCount?: number;
  maxSizeMb?: number;
  accept?: string;
  disabled?: boolean;
  readOnly?: boolean;
  bizType?: string;
  className?: string;
}

function formatFileSize(bytes?: number): string {
  if (!bytes || bytes <= 0) return '-';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function UnifiedFileUploader({
  value = [],
  onChange,
  multiple = true,
  maxCount = 10,
  maxSizeMb = 20,
  accept,
  disabled = false,
  readOnly = false,
  bizType,
  className,
}: UnifiedFileUploaderProps) {
  const inputRef = React.useRef<HTMLInputElement>(null);
  const [uploading, setUploading] = React.useState(false);
  const [previewUrl, setPreviewUrl] = React.useState<string | null>(null);
  const [previewTitle, setPreviewTitle] = React.useState<string>('');
  const [previewMime, setPreviewMime] = React.useState<string>('');

  const handleSelectFiles = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const selected = Array.from(e.target.files ?? []);
    e.target.value = '';
    if (selected.length === 0) return;

    if (value.length + selected.length > maxCount) {
      toast.error(`最多上传 ${maxCount} 个附件`);
      return;
    }

    setUploading(true);
    const uploaded: UploadedFileItem[] = [];
    try {
      for (const file of selected) {
        if (file.size > maxSizeMb * 1024 * 1024) {
          toast.error(`文件「${file.name}」超过 ${maxSizeMb}MB 上限`);
          continue;
        }
        const formData = new FormData();
        formData.append('file', file);
        if (bizType) {
          formData.append('bizType', bizType);
        }
        const res = await http.post<UploadedFileItem>('/auth/system/files/upload', formData, {
          headers: { 'Content-Type': 'multipart/form-data' },
        });
        uploaded.push({
          fileId: res.fileId,
          fileName: res.fileName || file.name,
          fileSize: res.fileSize ?? file.size,
          fileType: res.fileType ?? file.type,
          url: res.url,
        });
      }
      if (uploaded.length > 0) {
        const next = multiple ? [...value, ...uploaded] : [uploaded[uploaded.length - 1]];
        onChange?.(next);
        toast.success(`已上传 ${uploaded.length} 个附件`);
      }
    } catch (err) {
      toast.error(getErrorMessage(err, '附件上传失败'));
    } finally {
      setUploading(false);
    }
  };

  const handlePreview = async (item: UploadedFileItem) => {
    try {
      const ticketRes = await http.post<{ ticket?: string; previewUrl?: string; contentType?: string }>(
        '/auth/system/file/preview-ticket',
        { fileId: item.fileId },
      );
      const url =
        ticketRes.previewUrl ||
        (ticketRes.ticket
          ? `/api/auth/system/file/preview-content?ticket=${encodeURIComponent(ticketRes.ticket)}`
          : item.url || `/api/auth/system/files/${item.fileId}/content`);
      setPreviewTitle(item.fileName);
      setPreviewMime(ticketRes.contentType || item.fileType || '');
      setPreviewUrl(url);
    } catch {
      if (item.url) {
        setPreviewTitle(item.fileName);
        setPreviewMime(item.fileType || '');
        setPreviewUrl(item.url);
      } else {
        toast.error('当前文件暂不支持在线预览，请下载后查看');
      }
    }
  };

  const handleDownload = async (item: UploadedFileItem) => {
    try {
      const res = await http.get<{ url?: string }>(`/auth/system/file/${item.fileId}/url`, {
        silent: true,
      });
      const href = res?.url || item.url || `/api/auth/system/files/${item.fileId}/content`;
      const link = document.createElement('a');
      link.href = href;
      link.download = item.fileName;
      link.target = '_blank';
      document.body.appendChild(link);
      link.click();
      link.remove();
    } catch {
      const link = document.createElement('a');
      link.href = item.url || `/api/auth/system/files/${item.fileId}/content`;
      link.download = item.fileName;
      link.target = '_blank';
      document.body.appendChild(link);
      link.click();
      link.remove();
    }
  };

  const isImage =
    previewMime.startsWith('image/') ||
    /\.(png|jpe?g|gif|webp|bmp|svg)$/i.test(previewTitle);

  return (
    <div className={className}>
      {!readOnly ? (
        <div className="mb-2 flex items-center gap-2">
          <input
            ref={inputRef}
            type="file"
            multiple={multiple}
            accept={accept}
            disabled={disabled || uploading}
            className="hidden"
            onChange={(e) => void handleSelectFiles(e)}
          />
          <Button
            type="button"
            variant="outline"
            size="sm"
            disabled={disabled || uploading || value.length >= maxCount}
            onClick={() => inputRef.current?.click()}
          >
            {uploading ? (
              <IconLoader2 className="size-3.5 animate-spin" />
            ) : (
              <IconUpload className="size-3.5" />
            )}
            {uploading ? '上传中…' : '选择并上传附件'}
          </Button>
          <span className="text-[11px] text-muted-foreground">
            单个不超过 {maxSizeMb}MB，最多 {maxCount} 个
          </span>
        </div>
      ) : null}

      {value.length > 0 ? (
        <div className="space-y-1.5">
          {value.map((item) => (
            <div
              key={item.fileId}
              className="flex items-center justify-between gap-2 rounded-[6px] border border-border bg-muted/20 px-2.5 py-1.5 text-xs"
            >
              <div className="flex min-w-0 items-center gap-2">
                <IconFile className="size-3.5 shrink-0 text-muted-foreground" />
                <span className="truncate font-medium text-foreground">{item.fileName}</span>
                <span className="shrink-0 text-[11px] text-muted-foreground">
                  {formatFileSize(item.fileSize)}
                </span>
              </div>
              <div className="flex shrink-0 items-center gap-1">
                <Button
                  type="button"
                  size="icon-xs"
                  variant="ghost"
                  title="在线预览"
                  onClick={() => void handlePreview(item)}
                >
                  <IconEye className="size-3.5" />
                </Button>
                <Button
                  type="button"
                  size="icon-xs"
                  variant="ghost"
                  title="下载文件"
                  onClick={() => void handleDownload(item)}
                >
                  <IconDownload className="size-3.5" />
                </Button>
                {!readOnly && !disabled ? (
                  <Button
                    type="button"
                    size="icon-xs"
                    variant="ghost"
                    title="移除附件"
                    onClick={() => onChange?.(value.filter((f) => f.fileId !== item.fileId))}
                  >
                    <IconTrash className="size-3.5 text-destructive" />
                  </Button>
                ) : null}
              </div>
            </div>
          ))}
        </div>
      ) : readOnly ? (
        <div className="text-xs text-muted-foreground">暂无附件</div>
      ) : null}

      <Dialog open={Boolean(previewUrl)} onOpenChange={(open) => !open && setPreviewUrl(null)}>
        <DialogContent className="w-[780px] max-w-[92vw]">
          <DialogHeader>
            <DialogTitle className="truncate">{previewTitle || '文件预览'}</DialogTitle>
          </DialogHeader>
          <div className="flex max-h-[70vh] min-h-[360px] items-center justify-center overflow-auto rounded-[6px] border border-border bg-muted/20 p-2">
            {previewUrl ? (
              isImage ? (
                <img
                  src={previewUrl}
                  alt={previewTitle}
                  className="max-h-[65vh] max-w-full rounded object-contain"
                />
              ) : (
                <iframe
                  src={previewUrl}
                  title={previewTitle}
                  className="h-[65vh] w-full rounded border-0 bg-background"
                />
              )
            ) : null}
          </div>
        </DialogContent>
      </Dialog>
    </div>
  );
}
