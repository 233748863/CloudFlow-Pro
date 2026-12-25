import * as React from 'react';
import { cn } from '@/lib/utils';

/* 机械滚轮数字跳动组件（直接源自 @affectui number-ticker：逐位纵向滚轮 + 缓动插值 + 减少动态回退） */

interface DigitToken {
  key: string;
  digit: number;
}

interface StaticToken {
  key: string;
  char: string;
}

type TickerToken = DigitToken | StaticToken;

function tokenizeFormatted(text: string): TickerToken[] {
  const chars = Array.from(text);
  const result: TickerToken[] = [];
  let digitIdx = 0;
  let staticIdx = 0;
  for (let i = chars.length - 1; i >= 0; i--) {
    const ch = chars[i];
    if (ch >= '0' && ch <= '9') {
      result.unshift({ key: `d${digitIdx++}`, digit: ch.charCodeAt(0) - 48 });
    } else {
      result.unshift({ key: `s${staticIdx++}`, char: ch });
    }
  }
  return result;
}

const mod10 = (v: number) => ((v % 10) + 10) % 10;
const easeOutQuart = (t: number) => 1 - (1 - t) ** 4;

function applyTrackPosition(el: HTMLElement, pos: number) {
  el.style.transform = `translateY(${(-mod10(pos) / 11) * 100}%)`;
}

export interface NumberTickerProps {
  value: number;
  format?: (value: number) => string;
  duration?: number;
  delay?: number;
  className?: string;
}

export function NumberTicker({
  value,
  format,
  duration = 760,
  delay = 0,
  className,
}: NumberTickerProps) {
  const formatted = React.useMemo(() => {
    const safe = Number.isFinite(value) ? value : 0;
    if (format) return format(safe);
    return new Intl.NumberFormat('zh-CN', { maximumFractionDigits: 0 }).format(Math.round(safe));
  }, [value, format]);

  const tokens = React.useMemo(() => tokenizeFormatted(formatted), [formatted]);
  const rootRef = React.useRef<HTMLSpanElement>(null);
  const statesRef = React.useRef<Map<string, { pos: number; from: number; to: number }>>(new Map());
  const nodesRef = React.useRef<Map<string, HTMLSpanElement>>(new Map());
  const prevValueRef = React.useRef<number>(0);
  const goingUpRef = React.useRef<boolean>(true);
  const [visible, setVisible] = React.useState(false);

  React.useEffect(() => {
    const el = rootRef.current;
    if (!el || typeof IntersectionObserver === 'undefined') {
      setVisible(true);
      return;
    }
    let timer = 0;
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry?.isIntersecting) {
          observer.disconnect();
          timer = window.setTimeout(() => setVisible(true), delay);
        }
      },
      { threshold: 0.1 },
    );
    observer.observe(el);
    return () => {
      observer.disconnect();
      window.clearTimeout(timer);
    };
  }, [delay]);

  React.useEffect(() => {
    if (!visible) return;
    if (value !== prevValueRef.current) {
      goingUpRef.current = value >= prevValueRef.current;
      prevValueRef.current = value;
    }
    const reduced =
      typeof window !== 'undefined' &&
      window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const liveKeys = new Set<string>();
    for (const token of tokens) {
      if (!('digit' in token)) continue;
      liveKeys.add(token.key);
      const state = statesRef.current.get(token.key) ?? { pos: 0, from: 0, to: 0 };
      const delta = goingUpRef.current
        ? mod10(token.digit - state.pos)
        : -mod10(state.pos - token.digit);
      state.from = state.pos;
      state.to = state.pos + delta;
      if (reduced) {
        state.pos = state.from = state.to;
      }
      statesRef.current.set(token.key, state);
    }

    for (const key of statesRef.current.keys()) {
      if (!liveKeys.has(key)) statesRef.current.delete(key);
    }

    const paint = () => {
      for (const [key, state] of statesRef.current) {
        const node = nodesRef.current.get(key);
        if (node) applyTrackPosition(node, state.pos);
      }
    };

    if (reduced) {
      paint();
      return;
    }

    let frame = 0;
    const start = performance.now();
    const tick = (now: number) => {
      const progress = Math.min(1, (now - start) / duration);
      const eased = easeOutQuart(progress);
      for (const state of statesRef.current.values()) {
        state.pos = state.from + (state.to - state.from) * eased;
      }
      paint();
      if (progress < 1) {
        frame = requestAnimationFrame(tick);
      }
    };

    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [tokens, visible, value, duration]);

  return (
    <span
      ref={rootRef}
      data-slot="number-ticker"
      className={cn('cf-nt', className)}
      aria-live="polite"
    >
      <span className="sr-only">{formatted}</span>
      <span className="cf-nt__track" aria-hidden="true">
        {tokens.map((token) =>
          'digit' in token ? (
            <span key={token.key} className="cf-nt__col">
              <span
                className="cf-nt__stack"
                ref={(node) => {
                  if (node) {
                    nodesRef.current.set(token.key, node);
                    applyTrackPosition(node, statesRef.current.get(token.key)?.pos ?? 0);
                  } else {
                    nodesRef.current.delete(token.key);
                  }
                }}
              >
                {[0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 0].map((num, idx) => (
                  <span key={idx} className="cf-nt__cell">
                    {num}
                  </span>
                ))}
              </span>
            </span>
          ) : (
            <span key={token.key} className="cf-nt__static">
              {token.char}
            </span>
          ),
        )}
      </span>
    </span>
  );
}
