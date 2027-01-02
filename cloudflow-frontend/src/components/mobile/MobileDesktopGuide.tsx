import * as React from 'react';
import { IconArrowRight, IconDeviceDesktop, IconHome } from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import type { UnsupportedMobileRouteRule } from '@/config/mobileUnsupportedRoutes';

export interface MobileDesktopGuideProps {
  rule: UnsupportedMobileRouteRule;
  onGoHome: () => void;
  onContinueAnyway: () => void;
}

export function MobileDesktopGuide({
  rule,
  onGoHome,
  onContinueAnyway,
}: MobileDesktopGuideProps) {
  return (
    <section
      data-slot="mobile-desktop-guide"
      className="mx-auto flex w-full max-w-md flex-1 flex-col items-center justify-center px-5 py-10 text-center"
    >
      <div className="flex size-14 items-center justify-center rounded-2xl border border-border bg-card shadow-sm">
        <IconDeviceDesktop className="size-7 text-[var(--aui-primary)]" stroke={1.75} />
      </div>

      <h2 className="mt-4 text-base font-semibold text-foreground">
        「{rule.title}」建议在电脑端使用
      </h2>
      <p className="mt-2 text-xs leading-relaxed text-muted-foreground">
        {rule.reason}
      </p>

      <div className="mt-6 flex w-full flex-col gap-2.5">
        <Button
          type="button"
          className="min-h-11 w-full text-sm"
          onClick={onGoHome}
        >
          <IconHome className="mr-1.5 size-4" stroke={1.75} />
          返回工作台
        </Button>

        <Button
          type="button"
          variant="outline"
          className="min-h-11 w-full text-sm"
          onClick={onContinueAnyway}
        >
          仍要继续浏览（桌面视图）
          <IconArrowRight className="ml-1.5 size-4" stroke={1.75} />
        </Button>
      </div>
    </section>
  );
}
