import * as React from 'react';
import {
  IconClock,
  IconHistory,
  IconPlayerPause,
  IconPlayerPlay,
  IconServer,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';
import { Button } from '@/components/ui/button';

/* 1:1 移植 affectui Scheduled Runs：
 * 按微服务筛选 + 4 时段调度网格（含当前时间红线、过期斜纹、负载进度条）+ 点击卡片展开 Cron/执行控制。
 */

export interface ScheduledJobCard {
  id: string;
  title: string;
  service: string;
  cron?: string | null;
  scheduleLabel?: string;
  enabled: boolean;
  lastStatus?: string;
  lastTime?: string;
  detail?: string;
  slotIndex?: number; // 0=00:00, 1=06:00, 2=12:00, 3=18:00
  dayIndex?: number;  // 0=今日, 1=明日, 2=后日
  payload?: unknown;
}

export interface ScheduledRunsProps {
  title?: string;
  note?: string;
  jobs: ScheduledJobCard[];
  onTrigger?: (job: ScheduledJobCard) => void;
  onToggle?: (job: ScheduledJobCard) => void;
  onViewLogs?: (job: ScheduledJobCard) => void;
  className?: string;
}

const SESSIONS = ['00:00', '06:00', '12:00', '18:00'];
const DAYS = ['今日窗口', '明日窗口', '周期循环'];

function inferSlot(cron: string | null | undefined, fallbackIdx: number): number {
  const safeCron = typeof cron === 'string' ? cron.trim() : '';
  if (!safeCron) {
    return fallbackIdx % 4;
  }
  const parts = safeCron.split(/\s+/);
  const hrRaw = parts[2] || '';
  const m = hrRaw.match(/^(\d{1,2})/);
  if (m) {
    const h = Number(m[1]);
    if (h < 6) return 0;
    if (h < 12) return 1;
    if (h < 18) return 2;
    return 3;
  }
  return fallbackIdx % 4;
}

export function ScheduledRuns({
  title = '本周调度窗口视图',
  note = '每 6 小时为一个调度时段 · 红线标示当前执行时段',
  jobs,
  onTrigger,
  onToggle,
  onViewLogs,
  className,
}: ScheduledRunsProps) {
  const [selectedService, setSelectedService] = React.useState<string>('ALL');
  const [openJobId, setOpenJobId] = React.useState<string | null>(null);

  const services = React.useMemo(
    () => Array.from(new Set(jobs.map((j) => j.service).filter(Boolean))),
    [jobs],
  );

  const nowSlot = React.useMemo(() => {
    const h = new Date().getHours();
    return h < 6 ? 0 : h < 12 ? 1 : h < 18 ? 2 : 3;
  }, []);

  const slottedJobs = React.useMemo(
    () =>
      jobs.map((j, idx) => ({
        ...j,
        dayIdx: j.dayIndex ?? (j.enabled ? (idx % 3) : 2),
        slotIdx: j.slotIndex ?? inferSlot(j.cron, idx),
      })),
    [jobs],
  );

  const openJob = slottedJobs.find((j) => j.id === openJobId) ?? null;

  return (
    <section
      data-slot="scheduled-runs"
      aria-label={title}
      className={cn('ui-sr space-y-2', className)}
    >
      {/* 顶栏：标题 + 服务过滤芯片 */}
      <div className="flex flex-wrap items-center justify-between gap-2 px-2.5 pt-1">
        <div className="flex flex-wrap items-baseline gap-2">
          <h2 className="text-[13.5px] font-semibold text-[var(--aui-ink)]">{title}</h2>
          <span className="text-[11.5px] text-[var(--aui-muted)]">{note}</span>
        </div>

        <div className="flex flex-wrap items-center gap-1">
          <button
            type="button"
            onClick={() => setSelectedService('ALL')}
            className={cn(
              'h-7 cursor-pointer rounded-full px-2.5 text-[11.5px] font-medium transition-colors',
              selectedService === 'ALL'
                ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                : 'bg-[var(--aui-surface)] text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)] hover:text-[var(--aui-ink)]',
            )}
          >
            全部服务（{jobs.length}）
          </button>
          {services.map((svc) => (
            <button
              key={svc}
              type="button"
              onClick={() => setSelectedService(selectedService === svc ? 'ALL' : svc)}
              className={cn(
                'inline-flex h-7 cursor-pointer items-center gap-1 rounded-full px-2.5 text-[11.5px] font-medium transition-colors',
                selectedService === svc
                  ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                  : 'bg-[var(--aui-surface)] text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)] hover:text-[var(--aui-ink)]',
              )}
            >
              <IconServer className="size-3" stroke={1.8} />
              <span>{svc.replace(/^cloudflow-/, '')}</span>
            </button>
          ))}
        </div>
      </div>

      {/* 时段网格 */}
      <div className="overflow-x-auto rounded-[14px] bg-[var(--aui-surface)] p-3 shadow-[var(--aui-shadow-card)]">
        <div className="grid min-w-[680px] grid-cols-[64px_repeat(3,minmax(0,1fr))] gap-2">
          <div />
          {DAYS.map((day, dIdx) => (
            <div key={day} className="flex items-center justify-between px-2 py-1 text-[12px] font-semibold text-[var(--aui-ink)]">
              <span>{day}</span>
              {dIdx === 0 ? (
                <span className="rounded-full bg-[var(--aui-info-soft)] px-2 py-0.5 text-[10.5px] font-medium text-[var(--aui-info)]">
                  当前
                </span>
              ) : null}
            </div>
          ))}

          {SESSIONS.map((sess, sIdx) => (
            <React.Fragment key={sess}>
              <div className="flex items-start justify-end pt-2 pr-2 font-mono text-[11px] text-[var(--aui-muted)] tabular-nums">
                {sess}
              </div>
              {DAYS.map((_, dIdx) => {
                const isPast = dIdx === 0 && sIdx < nowSlot;
                const isNow = dIdx === 0 && sIdx === nowSlot;
                const cellJobs = slottedJobs.filter((j) => j.dayIdx === dIdx && j.slotIdx === sIdx);
                const loadPct = Math.min(100, cellJobs.length * 35);

                return (
                  <div
                    key={`${dIdx}-${sIdx}`}
                    data-past={isPast ? 'true' : undefined}
                    className="ui-sr__slot relative flex min-h-[82px] flex-col justify-between gap-1.5 rounded-[11px] border border-[var(--aui-border)] bg-[var(--aui-subtle)]/45 p-2"
                  >
                    {isNow ? (
                      <div className="pointer-events-none absolute -top-[1px] right-1 left-1 flex items-center">
                        <span className="size-2 rounded-full bg-[var(--aui-red)]" />
                        <span className="h-[1.5px] flex-1 bg-[var(--aui-red)]" />
                      </div>
                    ) : null}

                    <div className="space-y-1">
                      {cellJobs.length === 0 ? (
                        <div className="py-3 text-center text-[11px] text-[var(--aui-placeholder)]">
                          空闲时段
                        </div>
                      ) : (
                        cellJobs.map((job) => {
                          const dimmed = selectedService !== 'ALL' && job.service !== selectedService;
                          const selected = openJobId === job.id;
                          return (
                            <button
                              key={job.id}
                              type="button"
                              onClick={() => setOpenJobId(selected ? null : job.id)}
                              className={cn(
                                'flex w-full cursor-pointer items-center justify-between gap-1.5 rounded-[8px] bg-[var(--aui-surface)] px-2.5 py-1.5 text-left text-[12px] transition-all',
                                selected
                                  ? 'shadow-[0_0_0_1.5px_var(--aui-primary)]'
                                  : 'shadow-[var(--aui-shadow-card)] hover:shadow-[0_0_0_1px_var(--aui-border-strong)]',
                                dimmed && 'opacity-30',
                              )}
                            >
                              <span className="flex min-w-0 items-center gap-1.5">
                                <span
                                  className={cn(
                                    'size-1.5 shrink-0 rounded-full',
                                    job.enabled ? 'bg-[var(--aui-success)]' : 'bg-[var(--aui-muted)]',
                                  )}
                                />
                                <span className="truncate font-medium text-[var(--aui-ink)]">
                                  {job.title}
                                </span>
                              </span>
                              <span className="shrink-0 font-mono text-[10px] text-[var(--aui-muted)]">
                                {(job.service || 'system').replace(/^cloudflow-/, '')}
                              </span>
                            </button>
                          );
                        })
                      )}
                    </div>

                    <div className="h-1 w-full overflow-hidden rounded-full bg-[var(--aui-border)]">
                      <div
                        className="h-full rounded-full bg-[var(--aui-ink)] transition-all duration-300"
                        style={{ width: `${loadPct}%` }}
                      />
                    </div>
                  </div>
                );
              })}
            </React.Fragment>
          ))}
        </div>

        {/* 选中任务快捷控制条 */}
        {openJob ? (
          <div className="mt-3 flex flex-wrap items-center justify-between gap-3 rounded-[11px] bg-[var(--aui-subtle)] px-3.5 py-2.5 text-[12px]">
            <div className="min-w-0 space-y-0.5">
              <div className="flex items-center gap-2">
                <span className="font-semibold text-[var(--aui-ink)]">{openJob.title}</span>
                <span className="font-mono text-[11px] text-[var(--aui-muted)]">{openJob.cron || openJob.scheduleLabel || '固定间隔'}</span>
              </div>
              <div className="flex items-center gap-2 text-[11.5px] text-[var(--aui-muted)]">
                <IconClock className="size-3" stroke={1.7} />
                <span>{openJob.detail || openJob.service}</span>
                {openJob.lastTime ? <span>· 最近执行 {openJob.lastTime}</span> : null}
              </div>
            </div>
            <div className="flex items-center gap-1.5">
              {onToggle ? (
                <Button size="xs" variant="outline" onClick={() => onToggle(openJob)}>
                  <IconPlayerPause className="size-3.5" stroke={1.8} />
                  <span>{openJob.enabled ? '暂停调度' : '恢复启用'}</span>
                </Button>
              ) : null}
              {onViewLogs ? (
                <Button size="xs" variant="outline" onClick={() => onViewLogs(openJob)}>
                  <IconHistory className="size-3.5" stroke={1.8} />
                  <span>执行日志</span>
                </Button>
              ) : null}
              {onTrigger ? (
                <Button size="xs" onClick={() => onTrigger(openJob)}>
                  <IconPlayerPlay className="size-3.5" stroke={1.8} />
                  <span>立即执行</span>
                </Button>
              ) : null}
            </div>
          </div>
        ) : null}
      </div>
    </section>
  );
}
