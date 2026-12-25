import * as React from 'react';
import { cn } from '@/lib/utils';

/*
 * 源自 ui-vault affectui/glass-folder：
 * 3D 磨砂玻璃文件夹插画——悬停时半透明玻璃前袋微倾展开，三页文档呈扇形轻盈浮出。
 * 用于表单画廊、流程卡片与空状态视觉锚点。
 */

export type GlassFolderTone = 'blue' | 'indigo' | 'emerald' | 'amber' | 'rose';

export interface GlassFolderProps {
  tone?: GlassFolderTone;
  /** 文件夹玻璃封面上的轻量版本/类型标签 */
  badge?: string;
  size?: 'sm' | 'md';
  className?: string;
}

export function GlassFolder({
  tone = 'blue',
  badge,
  size = 'md',
  className,
}: GlassFolderProps) {
  return (
    <div
      data-slot="glass-folder"
      data-tone={tone}
      data-size={size}
      aria-hidden="true"
      className={cn('cf-gf', className)}
    >
      <div className="cf-gf__stage">
        {/* 文件夹背板与顶部页签 */}
        <div className="cf-gf__back">
          <span className="cf-gf__tab" />
        </div>

        {/* 内部三张可弹出文档页 */}
        <div className="cf-gf__doc cf-gf__doc--left">
          <span className="cf-gf__line cf-gf__line--short" />
          <span className="cf-gf__line" />
        </div>
        <div className="cf-gf__doc cf-gf__doc--mid">
          <span className="cf-gf__line cf-gf__line--title" />
          <span className="cf-gf__line" />
          <span className="cf-gf__line cf-gf__line--short" />
        </div>
        <div className="cf-gf__doc cf-gf__doc--right">
          <span className="cf-gf__line cf-gf__line--short" />
          <span className="cf-gf__line" />
        </div>

        {/* 半透明磨砂玻璃前口袋 */}
        <div className="cf-gf__front">
          <span className="cf-gf__glint" />
          {badge ? <span className="cf-gf__badge">{badge}</span> : null}
        </div>
      </div>
    </div>
  );
}
