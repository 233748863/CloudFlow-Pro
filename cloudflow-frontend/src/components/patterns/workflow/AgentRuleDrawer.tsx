import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlus, IconUserShare } from '@tabler/icons-react';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { RadioGroup } from '@/components/ui/radio-group';
import { MultiSelect } from '@/components/ui/multi-select';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { DelegateBoard, type DelegateBoardRule } from '@/components/ui/delegate-board';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { toast } from '@/components/ui/toast';
import {
  createAgentRule,
  deleteAgentRule,
  listAgentRules,
  listDefinitions,
  previewAgentRule,
  updateAgentRule,
} from '@/services/workflow';
import type { AgentRuleSaveReq, AgentRuleVO } from '@/services/workflow/types';

export interface AgentRuleDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}

function toLocalDateTimeInput(iso?: string): string {
  if (!iso) return '';
  return iso.replace(' ', 'T').slice(0, 16);
}

function toBackendDateTime(val: string): string {
  if (!val) return '';
  const cleaned = val.replace('T', ' ');
  return cleaned.length === 16 ? `${cleaned}:00` : cleaned;
}

export function AgentRuleDrawer({ open, onOpenChange }: AgentRuleDrawerProps) {
  const queryClient = useQueryClient();
  const [editingRule, setEditingRule] = React.useState<AgentRuleVO | null>(null);
  const [formOpen, setFormOpen] = React.useState(false);
  const [deleteTarget, setDeleteTarget] = React.useState<AgentRuleVO | null>(null);

  const [agentUserId, setAgentUserId] = React.useState<number | undefined>(undefined);
  const [agentUserName, setAgentUserName] = React.useState<string>('');
  const [agentMode, setAgentMode] = React.useState<'AGENT' | 'AGENT_ASSIST'>('AGENT');
  const [definitionIds, setDefinitionIds] = React.useState<string[]>([]);
  const [startTime, setStartTime] = React.useState('');
  const [endTime, setEndTime] = React.useState('');
  const [reason, setReason] = React.useState('');

  const rulesQuery = useQuery({
    queryKey: ['workflow', 'agent-rules'],
    queryFn: listAgentRules,
    enabled: open,
  });

  const defsQuery = useQuery({
    queryKey: ['workflow', 'definitions', 'agent-scope'],
    queryFn: () => listDefinitions({ status: 'ACTIVE', pageNum: 1, pageSize: 200 }),
    enabled: open,
    staleTime: 60_000,
  });

  const previewQuery = useQuery({
    queryKey: ['workflow', 'agent-preview', agentUserId, agentMode, definitionIds, startTime, endTime],
    queryFn: () =>
      previewAgentRule({
        agentUserId: agentUserId!,
        agentMode,
        definitionIds,
        startTime: toBackendDateTime(startTime),
        endTime: toBackendDateTime(endTime),
      }),
    enabled: formOpen && Boolean(agentUserId && startTime && endTime),
  });

  const openCreate = () => {
    setEditingRule(null);
    setAgentUserId(undefined);
    setAgentUserName('');
    setAgentMode('AGENT');
    setDefinitionIds([]);
    const now = new Date();
    const weekLater = new Date(now.getTime() + 7 * 86400_000);
    setStartTime(now.toISOString().slice(0, 16));
    setEndTime(weekLater.toISOString().slice(0, 16));
    setReason('');
    setFormOpen(true);
  };

  const openEdit = (rule: AgentRuleVO) => {
    setEditingRule(rule);
    setAgentUserId(rule.agentUserId);
    setAgentUserName(rule.agentUserName);
    setAgentMode(rule.agentMode === 'AGENT_ASSIST' ? 'AGENT_ASSIST' : 'AGENT');
    setDefinitionIds(rule.definitionIds ?? []);
    setStartTime(toLocalDateTimeInput(rule.startTime));
    setEndTime(toLocalDateTimeInput(rule.endTime));
    setReason(rule.reason ?? '');
    setFormOpen(true);
  };

  const saveMutation = useMutation({
    mutationFn: (payload: AgentRuleSaveReq) =>
      editingRule ? updateAgentRule(editingRule.ruleId, payload) : createAgentRule(payload),
    onSuccess: () => {
      toast.success(editingRule ? '代理规则已更新' : '代理规则已创建');
      setFormOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'agent-rules'] });
    },
  });

  const toggleMutation = useMutation({
    mutationFn: ({ rule, active }: { rule: AgentRuleVO; active: boolean }) =>
      updateAgentRule(rule.ruleId, {
        agentUserId: rule.agentUserId,
        agentMode: rule.agentMode === 'AGENT_ASSIST' ? 'AGENT_ASSIST' : 'AGENT',
        definitionIds: rule.definitionIds ?? [],
        startTime: rule.startTime ?? '',
        endTime: rule.endTime ?? '',
        reason: rule.reason,
        status: active ? 'ACTIVE' : 'DISABLED',
      }),
    onSuccess: () => {
      toast.success('代理规则状态已更新');
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'agent-rules'] });
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (ruleId: string) => deleteAgentRule(ruleId),
    onSuccess: () => {
      toast.success('代理规则已删除');
      setDeleteTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['workflow', 'agent-rules'] });
    },
  });

  const boardRules: DelegateBoardRule[] = (rulesQuery.data ?? []).map((r) => ({
    ruleId: r.ruleId,
    principalName: r.principalUserName,
    agentName: r.agentUserName,
    agentMode: r.agentMode,
    definitionNames: r.definitionNames ?? [],
    startTime: r.startTime,
    endTime: r.endTime,
    reason: r.reason,
    status: r.status,
    activeNow: r.activeNow,
    agentTodoLoad: r.agentTodoLoad,
  }));

  const definitionOptions = (defsQuery.data?.items ?? []).map((d) => ({
    value: d.definitionId,
    label: d.processName,
    subLabel: d.processKey,
  }));

  const handleSubmit = () => {
    if (!agentUserId) {
      toast.warning('请选择代理人');
      return;
    }
    if (!startTime || !endTime || startTime >= endTime) {
      toast.warning('请设置有效的代理起止时间');
      return;
    }
    saveMutation.mutate({
      agentUserId,
      agentMode,
      definitionIds,
      startTime: toBackendDateTime(startTime),
      endTime: toBackendDateTime(endTime),
      reason: reason.trim() || undefined,
      status: 'ACTIVE',
    });
  };

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" className="flex w-full max-w-[680px] flex-col gap-0 p-0 sm:max-w-[680px]">
          <SheetHeader className="border-b border-border px-6 py-4">
            <div className="flex items-center justify-between gap-3 pr-8">
              <div>
                <SheetTitle className="flex items-center gap-2 text-base">
                  <IconUserShare className="size-4 text-primary" />
                  个人审批代理设置
                </SheetTitle>
                <SheetDescription className="mt-0.5 text-xs">
                  配置生效时间窗、代理模式与适用流程范围，支持全权代理或协办意见
                </SheetDescription>
              </div>
              <Button type="button" size="sm" onClick={openCreate}>
                <IconPlus className="mr-1.5 size-3.5" />
                新增规则
              </Button>
            </div>
          </SheetHeader>

          <div className="flex-1 overflow-y-auto p-6">
            <DelegateBoard
              rules={boardRules}
              onEdit={(r) => {
                const raw = (rulesQuery.data ?? []).find((x) => x.ruleId === r.ruleId);
                if (raw) openEdit(raw);
              }}
              onToggleStatus={(r, active) => {
                const raw = (rulesQuery.data ?? []).find((x) => x.ruleId === r.ruleId);
                if (raw) toggleMutation.mutate({ rule: raw, active });
              }}
              onDelete={(r) => {
                const raw = (rulesQuery.data ?? []).find((x) => x.ruleId === r.ruleId);
                if (raw) setDeleteTarget(raw);
              }}
            />
          </div>
        </SheetContent>
      </Sheet>

      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{editingRule ? '编辑审批代理规则' : '新增审批代理规则'}</DialogTitle>
          </DialogHeader>

          <div className="space-y-3.5">
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">
                代理人 <span className="text-destructive">*</span>
              </label>
              <UnifiedOrgPicker
                mode="user"
                multiple={false}
                value={agentUserId}
                selectedLabel={agentUserName}
                placeholder="搜索并选择代理人…"
                onChange={(val, items) => {
                  setAgentUserId(typeof val === 'number' ? val : undefined);
                  setAgentUserName(items[0]?.name ?? '');
                }}
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">代理模式</label>
              <RadioGroup
                variant="card"
                orientation="horizontal"
                value={agentMode}
                onChange={(v) => setAgentMode(v as 'AGENT' | 'AGENT_ASSIST')}
                options={[
                  { value: 'AGENT', label: '全权代理', description: '代理人可直接执行同意/驳回操作' },
                  { value: 'AGENT_ASSIST', label: '协办意见', description: '代理人仅提供预审意见，最终由本人确认' },
                ]}
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">适用流程范围（留空表示全部流程）</label>
              <MultiSelect
                options={definitionOptions}
                value={definitionIds}
                onChange={setDefinitionIds}
                placeholder="全部已发布审批流程"
              />
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-foreground">开始时间</label>
                <Input type="datetime-local" value={startTime} onChange={(e) => setStartTime(e.target.value)} />
              </div>
              <div className="space-y-1.5">
                <label className="text-xs font-medium text-foreground">结束时间</label>
                <Input type="datetime-local" value={endTime} onChange={(e) => setEndTime(e.target.value)} />
              </div>
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">代理原因</label>
              <Textarea
                rows={2}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                placeholder="例如：年假外出、项目出差…"
              />
            </div>

            {previewQuery.data ? (
              <Alert variant={previewQuery.data.conflicts.length > 0 ? 'warning' : 'info'}>
                <AlertDescription>
                  预计影响当前待办 {previewQuery.data.affectedTodoCount} 项；代理人当前待办负载{' '}
                  {previewQuery.data.agentCurrentTodoLoad} 项。
                  {previewQuery.data.conflicts.length > 0 ? ` 冲突提示：${previewQuery.data.conflicts.join('；')}` : ''}
                </AlertDescription>
              </Alert>
            ) : null}
          </div>

          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setFormOpen(false)}>
              取消
            </Button>
            <Button type="button" size="sm" disabled={saveMutation.isPending} onClick={handleSubmit}>
              保存规则
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(o) => !o && setDeleteTarget(null)}
        title="删除审批代理规则"
        description={`确定要删除委托给「${deleteTarget?.agentUserName ?? ''}」的代理规则吗？`}
        alertMessage="删除后该规则立即失效，后续新到达的审批任务将不再路由给该代理人。"
        destructive
        confirmLabel="确认删除"
        loading={deleteMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) deleteMutation.mutate(deleteTarget.ruleId);
        }}
      />
    </>
  );
}
