import * as React from 'react';
import {
  IconBriefcase,
  IconCheck,
  IconChecklist,
  IconNotes,
  IconRefresh,
  IconUsers,
} from '@tabler/icons-react';
import { cn } from '@/lib/utils';

/* 1:1 对齐 affectui Project Flow 场景：
 * 动态呈现「项目/客户主卡 → 子任务分支 → 备忘与预算 → 协同角色团队」的贝塞尔虚线流转图，支持重播入场与点击下钻。
 */

export interface ProjectFlowSubtask {
  id: string;
  title: string;
  statusLabel: string;
  done?: boolean;
  assignee?: string;
}

export interface ProjectFlowRole {
  name: string;
  role: string;
}

export interface ProjectFlowProps {
  projectName: string;
  clientName?: string;
  statusLabel?: string;
  progressPercent?: number;
  noteText?: string;
  budgetText?: string;
  subtasks: ProjectFlowSubtask[];
  roles: ProjectFlowRole[];
  onOpenProject?: () => void;
  className?: string;
}

export function ProjectFlow({
  projectName,
  clientName = '企业交付项目',
  statusLabel = '进行中',
  progressPercent = 0,
  noteText = '点击项目行或右侧按钮进入完整 WBS 任务与工时工作台',
  budgetText,
  subtasks,
  roles,
  onOpenProject,
  className,
}: ProjectFlowProps) {
  const [replayKey, setReplayKey] = React.useState(0);
  const visibleTasks = subtasks.slice(0, 3);
  const visibleRoles = roles.slice(0, 4);

  return (
    <div
      key={replayKey}
      data-slot="project-flow"
      className={cn('ui-pflow shrink-0 px-5 py-4', className)}
    >
      <div className="mb-3 flex items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-[12px] text-[var(--aui-muted)]">
          <span className="inline-flex size-2 rounded-full bg-[var(--aui-blue)]" />
          <span>项目流转分支视图 · 实时关联当前选中项目</span>
        </div>
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            onClick={() => setReplayKey((k) => k + 1)}
            className="inline-flex h-6 cursor-pointer items-center gap-1 rounded-[7px] bg-[var(--aui-surface)] px-2 text-[11px] font-medium text-[var(--aui-muted)] shadow-[var(--aui-shadow-card)] hover:text-[var(--aui-ink)]"
          >
            <IconRefresh className="size-3" stroke={1.8} />
            <span>重播动效</span>
          </button>
          {onOpenProject ? (
            <button
              type="button"
              onClick={onOpenProject}
              className="inline-flex h-6 cursor-pointer items-center rounded-[7px] bg-[var(--aui-primary)] px-2.5 text-[11px] font-medium text-[var(--aui-on-primary)] transition-opacity hover:opacity-90"
            >
              打开项目工作台
            </button>
          ) : null}
        </div>
      </div>

      {/* 动态三段分支舞台 */}
      <div className="relative grid grid-cols-1 items-center gap-4 lg:grid-cols-12">
        {/* 连接贝塞尔流动虚线（桌面端居中层） */}
        <svg
          aria-hidden="true"
          viewBox="0 0 900 180"
          preserveAspectRatio="none"
          className="pointer-events-none absolute inset-0 hidden h-full w-full lg:block"
        >
          <path
            d="M 275 90 C 335 90, 340 42, 395 42"
            fill="none"
            stroke="var(--aui-blue)"
            strokeOpacity="0.45"
            strokeWidth="1.75"
            className="ui-pflow__beam"
          />
          <path
            d="M 275 90 C 335 90, 340 138, 395 138"
            fill="none"
            stroke="var(--aui-border-strong)"
            strokeWidth="1.75"
            className="ui-pflow__beam"
          />
          <path
            d="M 605 58 C 655 58, 660 90, 710 90"
            fill="none"
            stroke="var(--aui-teal)"
            strokeOpacity="0.55"
            strokeWidth="1.75"
            className="ui-pflow__beam"
          />
        </svg>

        {/* 左：主项目 / 客户核心卡 */}
        <div
          className="ui-pflow__card relative z-10 rounded-[14px] bg-[var(--aui-surface)] p-4 shadow-[var(--aui-shadow-card)] lg:col-span-4"
          style={{ animationDelay: '0ms' }}
        >
          <div className="flex items-start justify-between gap-2">
            <span className="inline-flex size-8 items-center justify-center rounded-[9px] bg-[var(--aui-subtle)] text-[var(--aui-ink)]">
              <IconBriefcase className="size-4" stroke={1.8} />
            </span>
            <span className="rounded-full bg-[var(--aui-info-soft)] px-2 py-0.5 text-[11px] font-medium text-[var(--aui-info)]">
              {statusLabel}
            </span>
          </div>
          <div className="mt-2.5 truncate text-[14px] font-semibold text-[var(--aui-ink)]">
            {projectName}
          </div>
          <div className="mt-0.5 truncate text-[12px] text-[var(--aui-muted)]">{clientName}</div>
          <div className="mt-3 space-y-1">
            <div className="flex items-center justify-between text-[11px] text-[var(--aui-muted)] tabular-nums">
              <span>整体推进度</span>
              <span className="font-semibold text-[var(--aui-ink)]">{Math.round(progressPercent)}%</span>
            </div>
            <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--aui-subtle)]">
              <div
                className="h-full rounded-full bg-[var(--aui-ink)] transition-all duration-500"
                style={{ width: `${progressPercent <= 0 ? 0 : Math.min(100, Math.max(4, progressPercent))}%` }}
              />
            </div>
          </div>
        </div>

        {/* 中：子任务分支 + 项目备忘 */}
        <div className="relative z-10 space-y-2.5 lg:col-span-5">
          <div
            className="ui-pflow__card rounded-[13px] bg-[var(--aui-surface)] p-3 shadow-[var(--aui-shadow-card)]"
            style={{ animationDelay: '120ms' }}
          >
            <div className="mb-2 flex items-center gap-1.5 text-[11.5px] font-semibold text-[var(--aui-ink)]">
              <IconChecklist className="size-3.5 text-[var(--aui-blue)]" stroke={1.8} />
              <span>子任务拆解分支（{subtasks.length}）</span>
            </div>
            {visibleTasks.length === 0 ? (
              <div className="py-2 text-[11.5px] text-[var(--aui-muted)]">暂无 WBS 子任务，可在下方看板直接新增</div>
            ) : (
              <div className="space-y-1.5">
                {visibleTasks.map((st) => (
                  <div
                    key={st.id}
                    className="flex items-center justify-between gap-2 rounded-[8px] bg-[var(--aui-subtle)] px-2.5 py-1.5 text-[12px]"
                  >
                    <span className="flex min-w-0 items-center gap-1.5">
                      <span
                        className={cn(
                          'grid size-4 shrink-0 place-items-center rounded-full',
                          st.done
                            ? 'bg-[var(--aui-success-soft)] text-[var(--aui-success)]'
                            : 'bg-[var(--aui-surface)] text-[var(--aui-muted)]',
                        )}
                      >
                        {st.done ? <IconCheck className="size-2.5" stroke={2.4} /> : <span className="size-1.5 rounded-full bg-current" />}
                      </span>
                      <span className="truncate font-medium text-[var(--aui-ink)]">{st.title}</span>
                    </span>
                    <span className="shrink-0 text-[11px] text-[var(--aui-muted)]">
                      {st.assignee || st.statusLabel}
                    </span>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div
            className="ui-pflow__card flex items-start gap-2 rounded-[13px] bg-[var(--aui-surface)] px-3 py-2.5 shadow-[var(--aui-shadow-card)]"
            style={{ animationDelay: '220ms' }}
          >
            <IconNotes className="mt-0.5 size-3.5 shrink-0 text-[var(--aui-muted)]" stroke={1.8} />
            <div className="min-w-0 flex-1 text-[11.5px] text-[var(--aui-muted)]">
              <div className="line-clamp-2 text-[var(--aui-ink)]">{noteText}</div>
              {budgetText ? <div className="mt-0.5 tabular-nums">预算口径：{budgetText}</div> : null}
            </div>
          </div>
        </div>

        {/* 右：协同角色分配 */}
        <div
          className="ui-pflow__card relative z-10 rounded-[14px] bg-[var(--aui-surface)] p-3.5 shadow-[var(--aui-shadow-card)] lg:col-span-3"
          style={{ animationDelay: '300ms' }}
        >
          <div className="mb-2 flex items-center gap-1.5 text-[11.5px] font-semibold text-[var(--aui-ink)]">
            <IconUsers className="size-3.5 text-[var(--aui-teal)]" stroke={1.8} />
            <span>协同角色分配</span>
          </div>
          {visibleRoles.length === 0 ? (
            <div className="py-2 text-[11.5px] text-[var(--aui-muted)]">待指派项目成员</div>
          ) : (
            <div className="space-y-1.5">
              {visibleRoles.map((r, idx) => (
                <div key={`${r.name}-${idx}`} className="flex items-center justify-between gap-2 rounded-[8px] bg-[var(--aui-subtle)] px-2.5 py-1.5 text-[12px]">
                  <span className="truncate font-medium text-[var(--aui-ink)]">{r.name}</span>
                  <span className="shrink-0 text-[11px] text-[var(--aui-muted)]">{r.role}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
