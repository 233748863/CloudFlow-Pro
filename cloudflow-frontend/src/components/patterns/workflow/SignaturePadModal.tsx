import * as React from 'react';
import { IconCheck, IconEraser, IconHistory, IconLoader2, IconSignature } from '@tabler/icons-react';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { toast } from '@/components/ui/toast';
import { getMySignature, saveMySignature } from '@/services/workflow';
import type { SignatureVO } from '@/services/workflow/types';

export interface SignaturePadModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  allowReuseLast?: boolean;
  onConfirm: (signature: SignatureVO) => void;
  title?: string;
}

export function SignaturePadModal({
  open,
  onOpenChange,
  allowReuseLast = true,
  onConfirm,
  title = '手写电子签名确认',
}: SignaturePadModalProps) {
  const canvasRef = React.useRef<HTMLCanvasElement>(null);
  const drawingRef = React.useRef(false);
  const [hasInk, setHasInk] = React.useState(false);
  const [saving, setSaving] = React.useState(false);
  const [lastSig, setLastSig] = React.useState<SignatureVO | null>(null);

  React.useEffect(() => {
    if (!open) return;
    setHasInk(false);
    const canvas = canvasRef.current;
    if (canvas) {
      const ctx = canvas.getContext('2d');
      if (ctx) {
        ctx.clearRect(0, 0, canvas.width, canvas.height);
        ctx.lineCap = 'round';
        ctx.lineJoin = 'round';
        ctx.lineWidth = 2.6;
        ctx.strokeStyle = '#171717';
      }
    }
    if (allowReuseLast) {
      void getMySignature()
        .then((sig) => setLastSig(sig && sig.fileId ? sig : null))
        .catch(() => setLastSig(null));
    }
  }, [allowReuseLast, open]);

  const getPoint = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    if (!canvas) return { x: 0, y: 0 };
    const rect = canvas.getBoundingClientRect();
    return {
      x: ((e.clientX - rect.left) / rect.width) * canvas.width,
      y: ((e.clientY - rect.top) / rect.height) * canvas.height,
    };
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    canvas.setPointerCapture(e.pointerId);
    drawingRef.current = true;
    const pt = getPoint(e);
    ctx.beginPath();
    ctx.moveTo(pt.x, pt.y);
    setHasInk(true);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (!drawingRef.current) return;
    const ctx = canvasRef.current?.getContext('2d');
    if (!ctx) return;
    const pt = getPoint(e);
    ctx.lineTo(pt.x, pt.y);
    ctx.stroke();
  };

  const handlePointerUp = () => {
    drawingRef.current = false;
  };

  const handleClear = () => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    setHasInk(false);
  };

  const handleSave = async () => {
    const canvas = canvasRef.current;
    if (!canvas || !hasInk) {
      toast.warning('请先在签字区内手写签名');
      return;
    }
    setSaving(true);
    try {
      const dataUrl = canvas.toDataURL('image/png');
      const saved = await saveMySignature({ dataUrl });
      onConfirm(saved);
      onOpenChange(false);
    } catch {
      toast.error('保存电子签名失败');
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={(next) => !saving && onOpenChange(next)}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <IconSignature className="size-4 text-primary" />
            {title}
          </DialogTitle>
          <DialogDescription>
            请在下方区域使用鼠标或触控笔手写签名，签名将存档并同步印入审批套打单。
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-3">
          <div className="relative overflow-hidden rounded-[12px] border border-dashed border-border bg-white">
            <canvas
              ref={canvasRef}
              width={560}
              height={220}
              onPointerDown={handlePointerDown}
              onPointerMove={handlePointerMove}
              onPointerUp={handlePointerUp}
              onPointerCancel={handlePointerUp}
              className="h-[200px] w-full touch-none cursor-crosshair"
            />
            {!hasInk ? (
              <div className="pointer-events-none absolute inset-0 flex items-center justify-center text-xs text-neutral-400">
                在此手写签名
              </div>
            ) : null}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2">
            <Button type="button" variant="outline" size="sm" onClick={handleClear} disabled={saving}>
              <IconEraser className="mr-1.5 size-3.5" />
              重写清空
            </Button>

            {allowReuseLast && lastSig ? (
              <Button
                type="button"
                variant="secondary"
                size="sm"
                disabled={saving}
                onClick={() => {
                  onConfirm(lastSig);
                  onOpenChange(false);
                }}
              >
                <IconHistory className="mr-1.5 size-3.5" />
                复用本人上次签名
              </Button>
            ) : null}
          </div>
        </div>

        <DialogFooter>
          <Button type="button" variant="outline" size="sm" disabled={saving} onClick={() => onOpenChange(false)}>
            取消
          </Button>
          <Button type="button" size="sm" disabled={!hasInk || saving} onClick={() => void handleSave()}>
            {saving ? <IconLoader2 className="mr-1.5 size-3.5 animate-spin" /> : <IconCheck className="mr-1.5 size-3.5" />}
            确认签名
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}
