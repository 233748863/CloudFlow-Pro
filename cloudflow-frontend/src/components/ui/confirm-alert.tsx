import * as React from 'react';
import { IconLoader2 } from '@tabler/icons-react';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Alert, AlertDescription, AlertTitle, type AlertTone } from '@/components/ui/alert';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';

export interface ConfirmAlertDialogProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  title: string;
  description: string;
  alertTitle?: string;
  alertMessage?: string;
  tone?: AlertTone;
  confirmLabel?: string;
  cancelLabel?: string;
  destructive?: boolean;
  requireReason?: boolean;
  reasonLabel?: string;
  reasonPlaceholder?: string;
  loading?: boolean;
  onConfirm: (reason: string) => void | Promise<void>;
}

export function ConfirmAlertDialog({
  open,
  onOpenChange,
  title,
  description,
  alertTitle,
  alertMessage,
  tone = 'warning',
  confirmLabel = '确认执行',
  cancelLabel = '取消',
  destructive = false,
  requireReason = false,
  reasonLabel = '操作原因',
  reasonPlaceholder = '请填写操作原因，该原因将记入审计日志…',
  loading = false,
  onConfirm,
}: ConfirmAlertDialogProps) {
  const [reason, setReason] = React.useState('');

  React.useEffect(() => {
    if (!open) setReason('');
  }, [open]);

  const canSubmit = !loading && (!requireReason || reason.trim().length > 0);

  return (
    <Dialog open={open} onOpenChange={(next) => !loading && onOpenChange(next)}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{title}</DialogTitle>
          <DialogDescription>{description}</DialogDescription>
        </DialogHeader>

        {alertMessage ? (
          <Alert variant={destructive ? 'error' : tone}>
            {alertTitle ? <AlertTitle>{alertTitle}</AlertTitle> : null}
            <AlertDescription>{alertMessage}</AlertDescription>
          </Alert>
        ) : null}

        {requireReason ? (
          <div className="space-y-1.5">
            <label className="text-xs font-medium text-foreground">
              {reasonLabel}
              <span className="ml-0.5 text-destructive">*</span>
            </label>
            <Textarea
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder={reasonPlaceholder}
              disabled={loading}
            />
          </div>
        ) : null}

        <DialogFooter>
          <Button type="button" variant="outline" size="sm" disabled={loading} onClick={() => onOpenChange(false)}>
            {cancelLabel}
          </Button>
          <Button
            type="button"
            variant={destructive ? 'destructive' : 'default'}
            size="sm"
            disabled={!canSubmit}
            onClick={() => void onConfirm(reason.trim())}
          >
            {loading ? <IconLoader2 className="mr-1.5 size-3.5 animate-spin" /> : null}
            {confirmLabel}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
