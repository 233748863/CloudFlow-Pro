import * as React from 'react';
import { Avatar as BaseAvatar } from '@base-ui/react/avatar';
import { cn } from '@/lib/utils';

const AVATAR_PALETTE = [
  'bg-blue-100 text-blue-700',
  'bg-emerald-100 text-emerald-700',
  'bg-amber-100 text-amber-800',
  'bg-violet-100 text-violet-700',
  'bg-sky-100 text-sky-700',
  'bg-rose-100 text-rose-700',
];

export function avatarToneClass(seed: string): string {
  let hash = 2166136261;
  for (let i = 0; i < seed.length; i += 1) {
    hash ^= seed.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  return AVATAR_PALETTE[Math.abs(hash) % AVATAR_PALETTE.length];
}

export function Avatar({
  className,
  size = 'default',
  ...props
}: React.ComponentProps<typeof BaseAvatar.Root> & {
  size?: 'xs' | 'sm' | 'default' | 'lg';
}) {
  return (
    <BaseAvatar.Root
      data-slot="avatar"
      data-size={size}
      className={cn(
        'group/avatar relative inline-flex shrink-0 items-center justify-center overflow-hidden rounded-full border border-border/80 select-none',
        size === 'xs' && 'size-5 text-[10px]',
        size === 'sm' && 'size-6 text-[11px]',
        size === 'default' && 'size-7 text-xs',
        size === 'lg' && 'size-9 text-sm',
        className,
      )}
      {...props}
    />
  );
}

export function AvatarImage({
  className,
  ...props
}: React.ComponentProps<typeof BaseAvatar.Image>) {
  return (
    <BaseAvatar.Image
      data-slot="avatar-image"
      className={cn('aspect-square size-full object-cover', className)}
      {...props}
    />
  );
}

export function AvatarFallback({
  className,
  seed,
  ...props
}: React.ComponentProps<typeof BaseAvatar.Fallback> & { seed?: string }) {
  return (
    <BaseAvatar.Fallback
      data-slot="avatar-fallback"
      className={cn(
        'flex size-full items-center justify-center font-semibold',
        seed ? avatarToneClass(seed) : 'bg-muted text-muted-foreground',
        className,
      )}
      {...props}
    />
  );
}
