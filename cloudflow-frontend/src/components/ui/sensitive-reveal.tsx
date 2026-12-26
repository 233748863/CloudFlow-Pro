import * as React from 'react';
import { IconEye, IconEyeOff, IconLoader2 } from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';

export interface SensitiveRevealTextProps {
  /** 默认脱敏展示文本 */
  masked?: string | null;
  /** 是否允许当前登录用户点击查看明文 */
  canReveal?: boolean;
  /** 按需调用受控解敏接口并返回明文展示文本 */
  onReveal: () => Promise<string | null | undefined>;
  fallback?: string;
  className?: string;
  auditToastMessage?: string;
}

/**
 * 列表/卡片场景专用的行内脱敏明文查看组件。
 * 默认显示脱敏值；有权限角色点击眼睛图标后请求后端解敏接口（同步写审计日志）并原位切换显示明文。
 */
export function SensitiveRevealText({
  masked,
  canReveal = false,
  onReveal,
  fallback = '—',
  className,
  auditToastMessage = '已展示敏感明文，本次查看已记入审计日志',
}: SensitiveRevealTextProps) {
  const [revealed, setRevealed] = React.useState<string | null>(null);
  const [loading, setLoading] = React.useState(false);

  React.useEffect(() => {
    setRevealed(null);
    setLoading(false);
  }, [masked]);

  const hasValue = Boolean(masked && masked.trim());
  const displayText = revealed !== null ? (revealed || fallback) : (masked || fallback);

  const handleClick = async (event: React.MouseEvent<HTMLButtonElement>) => {
    event.stopPropagation();
    event.preventDefault();
    if (revealed !== null) {
      setRevealed(null);
      return;
    }
    setLoading(true);
    try {
      const plain = await onReveal();
      setRevealed(plain ?? '');
      if (auditToastMessage) {
        toast({ message: auditToastMessage, state: 'info' });
      }
    } catch (err) {
      toast({ message: getErrorMessage(err, '无权查看敏感明文'), state: 'error' });
    } finally {
      setLoading(false);
    }
  };

  return (
    <span className={cn('inline-flex min-w-0 items-center gap-1 tabular-nums', className)}>
      <span className="truncate">{displayText}</span>
      {canReveal && hasValue ? (
        <button
          type="button"
          disabled={loading}
          title={revealed !== null ? '隐藏明文' : '查看明文（记入审计日志）'}
          aria-label={revealed !== null ? '隐藏明文' : '查看明文'}
          onClick={(e) => void handleClick(e)}
          className="inline-flex size-4 shrink-0 cursor-pointer items-center justify-center rounded text-slate-400 transition-colors hover:bg-slate-100 hover:text-primary disabled:cursor-wait dark:hover:bg-slate-800"
        >
          {loading ? (
            <IconLoader2 className="size-3 animate-spin" stroke={1.75} />
          ) : revealed !== null ? (
            <IconEyeOff className="size-3" stroke={1.75} />
          ) : (
            <IconEye className="size-3" stroke={1.75} />
          )}
        </button>
      ) : null}
    </span>
  );
}
