import * as React from 'react';
import { IconCloudUpload, IconLoader2 } from '@tabler/icons-react';
import { cn } from '@/lib/utils';

export interface MagneticDropzoneProps {
  onFilesSelected: (files: File[]) => void | Promise<void>;
  accept?: string;
  multiple?: boolean;
  maxSizeMb?: number;
  disabled?: boolean;
  loading?: boolean;
  title?: string;
  description?: string;
  className?: string;
}

export function MagneticDropzone({
  onFilesSelected,
  accept,
  multiple = true,
  maxSizeMb = 20,
  disabled = false,
  loading = false,
  title = '拖拽文件到此，或点击选择上传',
  description,
  className,
}: MagneticDropzoneProps) {
  const inputRef = React.useRef<HTMLInputElement>(null);
  const [dragOver, setDragOver] = React.useState(false);

  const handleFiles = (fileList: FileList | null) => {
    if (!fileList || fileList.length === 0 || disabled || loading) return;
    const files = Array.from(fileList);
    void onFilesSelected(files);
  };

  return (
    <div
      role="button"
      tabIndex={disabled ? -1 : 0}
      onClick={() => !disabled && !loading && inputRef.current?.click()}
      onKeyDown={(e) => {
        if ((e.key === 'Enter' || e.key === ' ') && !disabled && !loading) {
          e.preventDefault();
          inputRef.current?.click();
        }
      }}
      onDragOver={(e) => {
        e.preventDefault();
        if (!disabled && !loading) setDragOver(true);
      }}
      onDragLeave={() => setDragOver(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDragOver(false);
        handleFiles(e.dataTransfer.files);
      }}
      className={cn(
        'group flex flex-col items-center justify-center gap-1.5 rounded-[12px] border border-dashed px-4 py-5 text-center transition-all',
        dragOver
          ? 'scale-[1.005] border-primary bg-primary/5 shadow-sm'
          : 'border-border bg-muted/20 hover:border-primary/50 hover:bg-muted/35',
        (disabled || loading) && 'cursor-not-allowed opacity-55',
        !disabled && !loading && 'cursor-pointer',
        className,
      )}
    >
      <input
        ref={inputRef}
        type="file"
        accept={accept}
        multiple={multiple}
        disabled={disabled || loading}
        className="hidden"
        onChange={(e) => {
          handleFiles(e.target.files);
          e.target.value = '';
        }}
      />
      <div
        className={cn(
          'flex size-9 items-center justify-center rounded-full border border-border bg-card text-muted-foreground transition-colors group-hover:border-primary/40 group-hover:text-primary',
          dragOver && 'border-primary text-primary',
        )}
      >
        {loading ? (
          <IconLoader2 className="size-4 animate-spin" />
        ) : (
          <IconCloudUpload className="size-4" stroke={1.75} />
        )}
      </div>
      <div className="text-[13px] font-medium text-foreground">{loading ? '正在上传…' : title}</div>
      <div className="text-[11px] text-muted-foreground">
        {description ?? `单文件最大 ${maxSizeMb}MB${accept ? ` · 支持 ${accept}` : ''}`}
      </div>
    </div>
  );
}
