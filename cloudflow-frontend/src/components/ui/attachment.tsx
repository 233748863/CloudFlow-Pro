import * as React from 'react';
import {
  IconDownload,
  IconEye,
  IconFile,
  IconFileSpreadsheet,
  IconFileText,
  IconPhoto,
  IconTrash,
  IconX,
} from '@tabler/icons-react';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { cn } from '@/lib/utils';

export interface AttachmentItem {
  id: string;
  fileName: string;
  size?: number;
  extension?: string;
  fieldLabel?: string;
  previewUrl?: string;
  downloadUrl?: string;
}

export interface AttachmentListProps {
  items: AttachmentItem[];
  onDownload?: (item: AttachmentItem) => void;
  onRemove?: (item: AttachmentItem) => void;
  readOnly?: boolean;
  className?: string;
}

function formatBytes(size?: number): string {
  if (!size || size <= 0) return '';
  if (size < 1024) return `${size} B`;
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`;
  return `${(size / (1024 * 1024)).toFixed(2)} MB`;
}

function isImageExt(ext?: string, name?: string): boolean {
  const lower = (ext || name?.split('.').pop() || '').toLowerCase();
  return ['png', 'jpg', 'jpeg', 'gif', 'webp', 'bmp', 'svg'].includes(lower);
}

function isPdfExt(ext?: string, name?: string): boolean {
  const lower = (ext || name?.split('.').pop() || '').toLowerCase();
  return lower === 'pdf';
}

function FileIcon({ ext, name }: { ext?: string; name?: string }) {
  const lower = (ext || name?.split('.').pop() || '').toLowerCase();
  if (isImageExt(lower)) return <IconPhoto className="size-4 text-blue-600 dark:text-blue-400" stroke={1.75} />;
  if (['xls', 'xlsx', 'csv'].includes(lower)) {
    return <IconFileSpreadsheet className="size-4 text-emerald-600 dark:text-emerald-400" stroke={1.75} />;
  }
  if (['pdf', 'doc', 'docx', 'txt', 'md'].includes(lower)) {
    return <IconFileText className="size-4 text-amber-600 dark:text-amber-400" stroke={1.75} />;
  }
  return <IconFile className="size-4 text-muted-foreground" stroke={1.75} />;
}

export function AttachmentList({
  items,
  onDownload,
  onRemove,
  readOnly = false,
  className,
}: AttachmentListProps) {
  const [lightboxItem, setLightboxItem] = React.useState<AttachmentItem | null>(null);

  if (items.length === 0) {
    return <div className="text-xs text-muted-foreground">暂无附件</div>;
  }

  return (
    <>
      <div className={cn('grid gap-2 sm:grid-cols-2', className)}>
        {items.map((item) => {
          const canPreview = Boolean(item.previewUrl || item.downloadUrl) &&
            (isImageExt(item.extension, item.fileName) || isPdfExt(item.extension, item.fileName));
          return (
            <div
              key={item.id}
              className="group flex items-center gap-2.5 rounded-[10px] border border-border bg-card px-3 py-2 transition-colors hover:border-border/80 hover:bg-muted/25"
            >
              <div className="flex size-8 shrink-0 items-center justify-center rounded-[8px] bg-muted/60">
                <FileIcon ext={item.extension} name={item.fileName} />
              </div>
              <div className="min-w-0 flex-1">
                <div className="truncate text-[13px] font-medium text-foreground" title={item.fileName}>
                  {item.fileName}
                </div>
                <div className="flex items-center gap-1.5 text-[11px] text-muted-foreground">
                  {item.fieldLabel ? <span className="truncate">{item.fieldLabel}</span> : null}
                  {item.size ? <span>{formatBytes(item.size)}</span> : null}
                </div>
              </div>
              <div className="flex shrink-0 items-center gap-0.5">
                {canPreview ? (
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    className="size-7"
                    title="预览"
                    onClick={() => setLightboxItem(item)}
                  >
                    <IconEye className="size-3.5" />
                  </Button>
                ) : null}
                {onDownload || item.downloadUrl ? (
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    className="size-7"
                    title="下载"
                    onClick={() => {
                      if (onDownload) {
                        onDownload(item);
                      } else if (item.downloadUrl) {
                        window.open(item.downloadUrl, '_blank', 'noopener,noreferrer');
                      }
                    }}
                  >
                    <IconDownload className="size-3.5" />
                  </Button>
                ) : null}
                {!readOnly && onRemove ? (
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    className="size-7 text-muted-foreground hover:text-destructive"
                    title="移除"
                    onClick={() => onRemove(item)}
                  >
                    <IconTrash className="size-3.5" />
                  </Button>
                ) : null}
              </div>
            </div>
          );
        })}
      </div>

      <Dialog open={Boolean(lightboxItem)} onOpenChange={(o) => !o && setLightboxItem(null)}>
        <DialogContent className="max-w-4xl">
          <DialogHeader>
            <DialogTitle className="flex items-center justify-between pr-6 text-sm">
              <span className="truncate">{lightboxItem?.fileName}</span>
            </DialogTitle>
          </DialogHeader>
          {lightboxItem ? (
            <div className="flex max-h-[72vh] items-center justify-center overflow-auto rounded-[10px] border border-border bg-muted/30 p-2">
              {isImageExt(lightboxItem.extension, lightboxItem.fileName) ? (
                <img
                  src={lightboxItem.previewUrl ?? lightboxItem.downloadUrl}
                  alt={lightboxItem.fileName}
                  className="max-h-[68vh] max-w-full rounded object-contain"
                />
              ) : (
                <iframe
                  title={lightboxItem.fileName}
                  src={lightboxItem.previewUrl ?? lightboxItem.downloadUrl}
                  className="h-[68vh] w-full rounded border-0 bg-card"
                />
              )}
            </div>
          ) : null}
          <div className="flex justify-end gap-2">
            {lightboxItem && (onDownload || lightboxItem.downloadUrl) ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => {
                  if (onDownload) onDownload(lightboxItem);
                  else if (lightboxItem.downloadUrl) window.open(lightboxItem.downloadUrl, '_blank', 'noopener,noreferrer');
                }}
              >
                <IconDownload className="mr-1.5 size-3.5" />
                下载原件
              </Button>
            ) : null}
            <Button type="button" variant="secondary" size="sm" onClick={() => setLightboxItem(null)}>
              <IconX className="mr-1 size-3.5" />
              关闭
            </Button>
          </div>
        </DialogContent>
      </Dialog>
    </>
  );
}
