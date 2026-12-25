import * as React from 'react';
import { cn } from '@/lib/utils';

/* 源自 ui-vault affectui/segmented-control：弹性拉伸滑动胶囊 + 指针拖拽切换 + 自适应尺寸测量 */

export interface SegmentOption<T extends string = string> {
  value: T;
  label: React.ReactNode;
  icon?: React.ReactNode;
  count?: number | string;
  disabled?: boolean;
}

export interface SegmentedControlProps<T extends string = string> {
  options: SegmentOption<T>[];
  value: T;
  onChange: (value: T) => void;
  variant?: 'tray' | 'underline';
  size?: 'sm' | 'md';
  className?: string;
}

export function SegmentedControl<T extends string = string>({
  options,
  value,
  onChange,
  variant = 'tray',
  size = 'sm',
  className,
}: SegmentedControlProps<T>) {
  const rootRef = React.useRef<HTMLDivElement>(null);
  const trackRef = React.useRef<HTMLDivElement>(null);
  const pillRef = React.useRef<HTMLSpanElement>(null);
  const latestRef = React.useRef<T>(value);
  latestRef.current = value;
  const placedRef = React.useRef<T | undefined>(undefined);
  const dragRef = React.useRef<{ id: number; moved: boolean; startX: number } | null>(null);

  const getButtons = () =>
    Array.from(trackRef.current?.querySelectorAll<HTMLButtonElement>(':scope > button.cf-seg__opt') ?? []);

  const selectValue = React.useCallback(
    (next: T) => {
      const target = options.find((opt) => opt.value === next);
      if (!target || target.disabled || next === latestRef.current) return;
      latestRef.current = next;
      onChange(next);
    },
    [options, onChange],
  );

  const placePill = React.useCallback(
    (animate: boolean) => {
      const track = trackRef.current;
      const pill = pillRef.current;
      if (!track || !pill) return;
      const activeBtn = track.querySelector<HTMLButtonElement>(':scope > button.cf-seg__opt[data-active]');
      if (!activeBtn || activeBtn.offsetWidth === 0) {
        pill.style.opacity = '0';
        return;
      }
      const x = activeBtn.offsetLeft;
      const w = activeBtn.offsetWidth;
      const instant = !pill.dataset.ready || !animate;
      const prevLeft = Number.parseFloat(pill.style.left) || 0;
      if (!instant && x !== prevLeft) {
        pill.dataset.dir = x > prevLeft ? 'right' : 'left';
      }
      if (instant) {
        pill.style.transition = 'none';
      }
      pill.style.opacity = '1';
      pill.style.left = `${x}px`;
      pill.style.right = `${Math.max(0, track.clientWidth - x - w)}px`;
      if (instant) {
        pill.dataset.ready = '1';
        void pill.offsetWidth;
        pill.style.transition = '';
      }
    },
    [],
  );

  React.useLayoutEffect(() => {
    const first = placedRef.current === undefined;
    placedRef.current = value;
    placePill(!first);
  }, [value, options.length, variant, size, placePill]);

  React.useLayoutEffect(() => {
    const track = trackRef.current;
    if (!track || typeof ResizeObserver === 'undefined') return;
    let raf = 0;
    const ro = new ResizeObserver(() => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => placePill(false));
    });
    ro.observe(track);
    getButtons().forEach((btn) => ro.observe(btn));
    return () => {
      ro.disconnect();
      cancelAnimationFrame(raf);
    };
  }, [options.length, placePill]);

  const optionAt = (clientX: number): SegmentOption<T> | undefined => {
    let bestIdx = -1;
    let bestDist = Infinity;
    getButtons().forEach((btn, idx) => {
      const rect = btn.getBoundingClientRect();
      const dist = clientX < rect.left ? rect.left - clientX : clientX > rect.right ? clientX - rect.right : 0;
      if (dist < bestDist) {
        bestDist = dist;
        bestIdx = idx;
      }
    });
    return options[bestIdx];
  };

  const endPress = () => {
    dragRef.current = null;
    rootRef.current?.removeAttribute('data-pressed');
  };

  return (
    <div
      ref={rootRef}
      data-slot="segmented-control"
      data-variant={variant}
      className={cn('cf-seg', className)}
    >
      <div
        ref={trackRef}
        role="tablist"
        className="cf-seg__track"
        onPointerDown={(event) => {
          if (event.button !== 0) return;
          const opt = optionAt(event.clientX);
          if (!opt || opt.disabled) return;
          dragRef.current = { id: event.pointerId, moved: false, startX: event.clientX };
          rootRef.current?.setAttribute('data-pressed', '');
          selectValue(opt.value);
          try {
            event.currentTarget.setPointerCapture(event.pointerId);
          } catch {
            // 忽略不支持指针捕获的仿真事件
          }
        }}
        onPointerMove={(event) => {
          const drag = dragRef.current;
          if (!drag || drag.id !== event.pointerId) return;
          if (!drag.moved && Math.abs(event.clientX - drag.startX) < 3) return;
          drag.moved = true;
          const opt = optionAt(event.clientX);
          if (opt && !opt.disabled) selectValue(opt.value);
        }}
        onPointerUp={endPress}
        onPointerCancel={endPress}
        onLostPointerCapture={endPress}
      >
        <span ref={pillRef} className="cf-seg__pill" aria-hidden="true" />
        {options.map((opt) => {
          const active = opt.value === value;
          return (
            <button
              key={opt.value}
              type="button"
              role="tab"
              aria-selected={active}
              data-active={active || undefined}
              disabled={opt.disabled}
              onClick={() => selectValue(opt.value)}
              className={cn(
                'cf-seg__opt outline-none focus-visible:ring-2 focus-visible:ring-ring/40',
                variant === 'underline'
                  ? 'h-8 px-1 pb-1.5 text-[13px]'
                  : size === 'sm'
                    ? 'h-7 px-2.5 text-xs'
                    : 'h-8 px-3 text-[13px]',
              )}
            >
              {opt.icon ? <span className="inline-flex shrink-0 items-center">{opt.icon}</span> : null}
              <span>{opt.label}</span>
              {opt.count !== undefined ? (
                <span
                  className={cn(
                    'inline-flex min-w-[18px] items-center justify-center rounded-full px-1.5 py-[1px] text-[10.5px] font-semibold tabular-nums transition-colors',
                    active
                      ? 'bg-primary/12 text-primary'
                      : 'bg-slate-200/80 text-slate-600 dark:bg-slate-700/80 dark:text-slate-300',
                  )}
                >
                  {opt.count}
                </span>
              ) : null}
            </button>
          );
        })}
      </div>
    </div>
  );
}
