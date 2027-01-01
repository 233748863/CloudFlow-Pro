import * as React from 'react';
import { Tabs as BaseTabs } from '@base-ui/react/tabs';
import { cn } from '@/lib/utils';

/* 1:1 复用 ui-vault kobra/tabs（圆角胶囊浮起滑块 + tabs-copy 逐像素切色层 + 激活态平滑展开图标） */

export type TabsListVariant = 'band' | 'tray';
export type TabsIndicatorStyle = 'pill' | 'underline';
export type TabsIconsMode = 'active' | 'all' | 'none';

interface TabsListContextValue {
  indicator: TabsIndicatorStyle;
  raised: boolean;
  icons: TabsIconsMode;
  copy: string | null;
}

const TabsValueContext = React.createContext<unknown>(undefined);
const TabsListContext = React.createContext<TabsListContextValue>({
  indicator: 'pill',
  raised: true,
  icons: 'active',
  copy: null,
});

export function Tabs({
  className,
  orientation = 'horizontal',
  value,
  defaultValue,
  onValueChange,
  ...props
}: React.ComponentProps<typeof BaseTabs.Root>) {
  const [internalValue, setInternalValue] = React.useState<unknown>(defaultValue ?? 0);
  const currentValue = value === undefined ? internalValue : value;

  return (
    <TabsValueContext.Provider value={currentValue}>
      <BaseTabs.Root
        data-slot="tabs"
        orientation={orientation}
        value={value}
        defaultValue={defaultValue}
        onValueChange={(nextValue, eventDetails) => {
          onValueChange?.(nextValue, eventDetails);
          if (!eventDetails.isCanceled) {
            setInternalValue(nextValue);
          }
        }}
        className={cn('group/tabs flex min-h-0 min-w-0 flex-col', className)}
        {...props}
      />
    </TabsValueContext.Provider>
  );
}

const buildInnerTrackClass = (indicator: TabsIndicatorStyle) =>
  cn(
    'inline-flex w-fit items-center text-[13px] group-data-[orientation=vertical]/tabs:flex-col group-data-[orientation=vertical]/tabs:items-stretch',
    indicator === 'pill' && 'p-1',
  );

export interface TabsListProps extends React.ComponentProps<typeof BaseTabs.List> {
  variant?: TabsListVariant;
  indicator?: TabsIndicatorStyle;
  flat?: boolean;
  icons?: TabsIconsMode;
  extra?: React.ReactNode;
}

export function TabsList({
  className,
  variant,
  indicator = 'pill',
  flat = false,
  icons = 'active',
  extra,
  children,
  ...props
}: TabsListProps) {
  const resolvedVariant: TabsListVariant =
    variant ?? (typeof className === 'string' && /\bw-fit\b/.test(className) ? 'tray' : 'band');
  const raised = indicator === 'pill' && !flat;
  const copyColor = indicator === 'pill' && flat ? 'text-background' : 'text-[var(--aui-primary)]';
  const activeValue = React.useContext(TabsValueContext);
  const listRef = React.useRef<HTMLDivElement>(null);

  const trackClass = buildInnerTrackClass(indicator);
  const trayMergedClass = resolvedVariant === 'tray' ? cn(trackClass, className) : trackClass;

  React.useLayoutEffect(() => {
    const listEl = listRef.current;
    if (!listEl) return;

    const measure = () => {
      const triggers = Array.from(
        listEl.querySelectorAll<HTMLElement>(':scope > [data-slot="tabs-trigger"]'),
      );
      const activeIdx = triggers.findIndex((el) => el.hasAttribute('data-active'));
      const hasAnimatedIcons = triggers.some(
        (el) => el.querySelector('[data-slot="tabs-icon"]') !== null,
      );

      if (listEl.getAttribute('aria-orientation') === 'vertical' || activeIdx < 0 || !hasAnimatedIcons) {
        listEl.style.removeProperty('--tab-target-left');
        listEl.style.removeProperty('--tab-target-width');
        return;
      }

      const targetWidths = triggers.map((el) => {
        const iconSlot = el.querySelector<HTMLElement>('[data-slot="tabs-icon"]');
        if (!iconSlot) return el.offsetWidth;
        const shown = iconSlot.hasAttribute('data-shown');
        const innerWidth = iconSlot.firstElementChild instanceof HTMLElement ? iconSlot.firstElementChild.offsetWidth : 0;
        return el.offsetWidth - iconSlot.offsetWidth + (shown ? innerWidth : 0);
      });

      const prefixWidth = targetWidths.slice(0, activeIdx).reduce((sum, w) => sum + w, 0);
      const firstEl = triggers[0];
      let targetLeft = firstEl.offsetLeft + prefixWidth;
      if (getComputedStyle(listEl).direction === 'rtl') {
        const totalTarget = targetWidths.reduce((sum, w) => sum + w, 0);
        const totalActual = triggers.reduce((sum, el) => sum + el.offsetWidth, 0);
        targetLeft = firstEl.offsetLeft + firstEl.offsetWidth - totalActual + totalTarget - prefixWidth - targetWidths[activeIdx];
      }

      listEl.style.setProperty('--tab-target-left', `${String(targetLeft)}px`);
      listEl.style.setProperty('--tab-target-width', `${String(targetWidths[activeIdx])}px`);
    };

    measure();
    if (typeof ResizeObserver === 'undefined') return undefined;
    const ro = new ResizeObserver(measure);
    ro.observe(listEl);
    return () => ro.disconnect();
  }, [activeValue, icons]);

  const kobraList = (
    <BaseTabs.List
      ref={listRef}
      data-slot="tabs-list"
      data-variant={resolvedVariant}
      data-indicator={indicator}
      data-flat={flat || undefined}
      className={cn(
        'kobra-tabs-list relative isolate max-w-full overflow-x-auto overscroll-x-contain [scrollbar-width:none] [&::-webkit-scrollbar]:hidden',
        indicator === 'pill'
          ? 'rounded-full'
          : 'after:absolute after:rounded-full after:bg-border group-data-[orientation=horizontal]/tabs:after:inset-x-0 group-data-[orientation=horizontal]/tabs:after:bottom-0 group-data-[orientation=horizontal]/tabs:after:h-0.5 group-data-[orientation=vertical]/tabs:after:inset-y-0 group-data-[orientation=vertical]/tabs:after:end-0 group-data-[orientation=vertical]/tabs:after:w-0.5',
        trayMergedClass,
      )}
      {...props}
    >
      <TabsListContext.Provider value={{ indicator, raised, icons, copy: null }}>
        {children}
      </TabsListContext.Provider>
      <BaseTabs.Indicator data-slot="tabs-indicator" className="tabs-indicator">
        <span
          data-indicator={indicator}
          className={cn(
            'tabs-bar',
            raised ? 'sliding-tab-face' : 'bg-foreground',
            indicator === 'pill' ? !raised && 'shadow-sm' : 'z-[1]',
          )}
        />
        <span
          aria-hidden="true"
          inert
          data-indicator={indicator}
          className={cn(
            trayMergedClass,
            'tabs-copy absolute inset-0 z-20 m-0 size-auto border-transparent bg-transparent shadow-none before:hidden after:hidden',
          )}
        >
          <TabsListContext.Provider value={{ indicator, raised, icons, copy: copyColor }}>
            {children}
          </TabsListContext.Provider>
        </span>
      </BaseTabs.Indicator>
    </BaseTabs.List>
  );

  if (resolvedVariant === 'band') {
    return (
      <div
        data-slot="tabs-band"
        className={cn(
          'cf-tabs-band flex shrink-0 flex-wrap items-center justify-between gap-2 px-5 py-2',
          className,
        )}
      >
        {kobraList}
        {extra ? <div className="flex shrink-0 items-center gap-1.5">{extra}</div> : null}
      </div>
    );
  }

  return kobraList;
}

export interface TabsTriggerProps extends React.ComponentProps<typeof BaseTabs.Tab> {
  icon?: React.ReactNode;
}

export function TabsTrigger({ className, value, icon, children, ...props }: TabsTriggerProps) {
  const { indicator, raised, icons, copy } = React.useContext(TabsListContext);
  const activeValue = React.useContext(TabsValueContext);
  const showIcon = Boolean(icon) && icons !== 'none' && (icons === 'all' || activeValue === value);

  const baseClass = cn(
    'relative z-10 inline-flex shrink-0 items-center justify-center gap-1.5 rounded-full font-medium whitespace-nowrap group-data-[orientation=vertical]/tabs:justify-start',
    indicator === 'pill' ? 'h-8 px-3.5 text-[13px]' : 'px-3 pt-1 pb-2.5 text-[13px]',
  );

  const content = (
    <>
      {icon ? (
        <span
          data-slot="tabs-icon"
          data-shown={showIcon || undefined}
          className="tabs-icon-slot"
        >
          <span className="pointer-events-none flex w-max items-center pe-1.5 [&_svg:not([class*='size-'])]:size-4">
            <span aria-hidden="true" className="tabs-icon flex">
              {icon}
            </span>
          </span>
        </span>
      ) : null}
      {children}
    </>
  );

  if (copy !== null) {
    return <span className={cn(baseClass, className, copy)}>{content}</span>;
  }

  return (
    <BaseTabs.Tab
      data-slot="tabs-trigger"
      value={value}
      className={cn(
        baseClass,
        'cursor-pointer text-[#6B6B76] transition-[transform,color,box-shadow] duration-150 ease-out outline-none hover:text-[#171717] focus-visible:ring-2 focus-visible:ring-ring/40 active:not-data-active:scale-[0.985] data-disabled:pointer-events-none data-disabled:opacity-50 dark:text-[#9A9AA2] dark:hover:text-[#F4F4F5] motion-reduce:transition-none motion-reduce:active:scale-100',
        raised && 'text-[#5C5C66] dark:text-[#9A9AA2]',
        className,
      )}
      {...props}
    >
      {content}
    </BaseTabs.Tab>
  );
}

export function TabsContent({ className, ...props }: React.ComponentProps<typeof BaseTabs.Panel>) {
  return (
    <BaseTabs.Panel
      data-slot="tabs-content"
      className={cn('min-h-0 flex-1 overflow-y-auto pt-3 outline-none', className)}
      {...props}
    />
  );
}
