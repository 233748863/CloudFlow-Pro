import * as React from 'react';
import { IconPlus, IconTrash } from '@tabler/icons-react';
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from '@/components/ui/accordion';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { MultiSelect } from '@/components/ui/multi-select';
import { Switch } from '@/components/ui/switch';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { CodeBlockClean } from '@/components/ui/code-block-clean';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { flattenFormItems } from '@/components/patterns/workflow';
import type {
  ApproverSource,
  BusinessTypeOptionVO,
  CategoryTreeVO,
  ConditionRule,
  DedupMode,
  FormItemVO,
  FormSchemaDsl,
  SignMode,
  WorkflowEdgeDef,
  WorkflowGraphDsl,
  WorkflowNodeConfig,
  WorkflowNodeDef,
} from '@/services/workflow/types';
import { NODE_META_MAP } from './designerUtils';

export interface DesignerMetaState {
  processName: string;
  processKey: string;
  categoryId?: number;
  businessType?: string;
  description?: string;
  formId?: string;
  startPermType: string;
  startPermTargets: number[];
}

export interface NodeInspectorPanelProps {
  meta: DesignerMetaState;
  onMetaChange: (patch: Partial<DesignerMetaState>) => void;
  graph: WorkflowGraphDsl;
  onGraphChange: (next: WorkflowGraphDsl) => void;
  selectedNode: WorkflowNodeDef | null;
  selectedEdge: WorkflowEdgeDef | null;
  formSchema?: FormSchemaDsl | null;
  categories: CategoryTreeVO[];
  forms: FormItemVO[];
  businessTypes: BusinessTypeOptionVO[];
  onDeleteEdge?: (edgeId: string) => void;
}

const APPROVER_SOURCE_OPTIONS: Array<{ value: ApproverSource; label: string }> = [
  { value: 'DEPT_MANAGER', label: '发起人部门主管' },
  { value: 'FORM_DEPT_MANAGER', label: '表单所选部门的主管' },
  { value: 'MULTI_LEVEL_MANAGER', label: '连续多级主管（可封顶）' },
  { value: 'SPECIFIED_USERS', label: '指定成员' },
  { value: 'ROLE', label: '指定角色' },
  { value: 'DEPT', label: '指定部门全员' },
  { value: 'INITIATOR', label: '发起人本人' },
  { value: 'INITIATOR_SELECTED', label: '发起人自选审批人' },
  { value: 'FORM_USER_FIELD', label: '表单内人员字段' },
  { value: 'FROZEN_FROM_CALLER', label: '业务侧服务端冻结人' },
];

const SIGN_MODE_OPTIONS: Array<{ value: SignMode; label: string }> = [
  { value: 'SINGLE', label: '单人审批' },
  { value: 'ANY', label: '或签（任一人通过）' },
  { value: 'ALL', label: '会签（全部人通过）' },
  { value: 'PERCENT', label: '比例会签（达百分比通过）' },
  { value: 'SEQUENTIAL', label: '顺序签（依次审批）' },
  { value: 'WEIGHT', label: '职级/自定义权重票签' },
];

function flattenCategories(list: CategoryTreeVO[], prefix = ''): Array<{ id: number; label: string }> {
  const out: Array<{ id: number; label: string }> = [];
  for (const c of list) {
    out.push({ id: c.categoryId, label: prefix ? `${prefix} / ${c.categoryName}` : c.categoryName });
    if (c.children?.length) {
      out.push(...flattenCategories(c.children, prefix ? `${prefix} / ${c.categoryName}` : c.categoryName));
    }
  }
  return out;
}

export function NodeInspectorPanel({
  meta,
  onMetaChange,
  graph,
  onGraphChange,
  selectedNode,
  selectedEdge,
  formSchema,
  categories,
  forms,
  businessTypes,
  onDeleteEdge,
}: NodeInspectorPanelProps) {
  const flatFields = React.useMemo(() => flattenFormItems(formSchema?.items), [formSchema]);
  const fieldOptions = React.useMemo(
    () => flatFields.map((f) => ({ value: f.id, label: `${f.label} (${f.id})` })),
    [flatFields],
  );
  const flatCats = React.useMemo(() => flattenCategories(categories), [categories]);

  const updateNode = (patch: Partial<WorkflowNodeDef>) => {
    if (!selectedNode) return;
    onGraphChange({
      ...graph,
      nodes: graph.nodes.map((n) => (n.id === selectedNode.id ? { ...n, ...patch } : n)),
    });
  };

  const updateConfig = (patch: Partial<WorkflowNodeConfig>) => {
    if (!selectedNode) return;
    updateNode({ config: { ...selectedNode.config, ...patch } });
  };

  const updateEdge = (patch: Partial<WorkflowEdgeDef>) => {
    if (!selectedEdge) return;
    onGraphChange({
      ...graph,
      edges: graph.edges.map((e) => (e.id === selectedEdge.id ? { ...e, ...patch } : e)),
    });
  };

  /* ==================== 连线与分支条件检查器 ==================== */
  if (selectedEdge) {
    const group = selectedEdge.conditionGroup ?? { logic: 'AND', rules: [] };
    const setRules = (rules: ConditionRule[]) =>
      updateEdge({ conditionGroup: { ...group, rules } });

    return (
      <div className="flex h-full flex-col overflow-y-auto p-4">
        <div className="mb-3 flex items-center justify-between border-b border-border pb-2.5">
          <div>
            <div className="text-xs font-semibold text-foreground">连线与条件分支配置</div>
            <div className="font-mono text-[10px] text-muted-foreground">{selectedEdge.id}</div>
          </div>
          {onDeleteEdge ? (
            <Button
              type="button"
              variant="ghost"
              size="icon"
              className="size-7 text-muted-foreground hover:text-destructive"
              onClick={() => onDeleteEdge(selectedEdge.id)}
            >
              <IconTrash className="size-3.5" />
            </Button>
          ) : null}
        </div>

        <div className="space-y-3">
          <div className="space-y-1">
            <label className="text-xs font-medium text-foreground">分支名称</label>
            <Input
              value={selectedEdge.label ?? ''}
              onChange={(e) => updateEdge({ label: e.target.value })}
              placeholder="例如：金额大于 10000"
            />
          </div>

          <div className="grid grid-cols-2 gap-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">优先级（小优先）</label>
              <Input
                type="number"
                value={selectedEdge.priority ?? 1}
                onChange={(e) => updateEdge({ priority: Number(e.target.value) || 1 })}
              />
            </div>
            <div className="flex items-end pb-1.5">
              <label className="inline-flex items-center gap-2 text-xs">
                <Switch
                  checked={Boolean(selectedEdge.isDefault)}
                  onCheckedChange={(c) => updateEdge({ isDefault: c })}
                />
                <span>设为默认兜底分支</span>
              </label>
            </div>
          </div>

          {!selectedEdge.isDefault ? (
            <div className="space-y-2.5 rounded-[10px] border border-border bg-muted/20 p-3">
              <div className="flex items-center justify-between">
                <span className="text-xs font-semibold text-foreground">可视化条件规则</span>
                <Select
                  value={group.logic}
                  onValueChange={(v) => updateEdge({ conditionGroup: { ...group, logic: v as 'AND' | 'OR' } })}
                >
                  <SelectTrigger className="h-7 w-24 text-[11px]">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="AND">全部满足</SelectItem>
                    <SelectItem value="OR">任一满足</SelectItem>
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-2">
                {group.rules.map((rule, idx) => (
                  <div key={idx} className="space-y-1.5 rounded-[8px] border border-border bg-card p-2">
                    <div className="flex items-center gap-1.5">
                      {fieldOptions.length > 0 ? (
                        <Select
                          value={rule.field}
                          onValueChange={(v) =>
                            setRules(group.rules.map((r, i) => (i === idx ? { ...r, field: v } : r)))
                          }
                        >
                          <SelectTrigger className="h-7 flex-1 text-[11px]">
                            <SelectValue placeholder="选择字段" />
                          </SelectTrigger>
                          <SelectContent>
                            {fieldOptions.map((fo) => (
                              <SelectItem key={fo.value} value={fo.value}>
                                {fo.label}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      ) : (
                        <Input
                          value={rule.field}
                          onChange={(e) =>
                            setRules(group.rules.map((r, i) => (i === idx ? { ...r, field: e.target.value } : r)))
                          }
                          placeholder="字段键名"
                          className="h-7 flex-1 text-[11px]"
                        />
                      )}
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon"
                        className="size-7 shrink-0 text-muted-foreground hover:text-destructive"
                        onClick={() => setRules(group.rules.filter((_, i) => i !== idx))}
                      >
                        <IconTrash className="size-3.5" />
                      </Button>
                    </div>
                    <div className="grid grid-cols-[100px_1fr] gap-1.5">
                      <Select
                        value={rule.operator}
                        onValueChange={(v) =>
                          setRules(
                            group.rules.map((r, i) =>
                              i === idx ? { ...r, operator: v as ConditionRule['operator'] } : r,
                            ),
                          )
                        }
                      >
                        <SelectTrigger className="h-7 text-[11px]">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="EQ">等于</SelectItem>
                          <SelectItem value="NEQ">不等于</SelectItem>
                          <SelectItem value="GT">大于</SelectItem>
                          <SelectItem value="GTE">大于等于</SelectItem>
                          <SelectItem value="LT">小于</SelectItem>
                          <SelectItem value="LTE">小于等于</SelectItem>
                          <SelectItem value="IN">属于</SelectItem>
                          <SelectItem value="CONTAINS">包含</SelectItem>
                          <SelectItem value="IS_EMPTY">为空</SelectItem>
                          <SelectItem value="NOT_EMPTY">非空</SelectItem>
                        </SelectContent>
                      </Select>
                      <Input
                        value={String(rule.value ?? '')}
                        onChange={(e) =>
                          setRules(group.rules.map((r, i) => (i === idx ? { ...r, value: e.target.value } : r)))
                        }
                        placeholder="阈值 / 比较值"
                        className="h-7 text-[11px]"
                      />
                    </div>
                  </div>
                ))}
              </div>

              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-7 w-full text-xs"
                onClick={() =>
                  setRules([
                    ...group.rules,
                    { field: flatFields[0]?.id ?? 'amount', operator: 'GT', value: '0' },
                  ])
                }
              >
                <IconPlus className="mr-1 size-3.5" />
                添加条件行
              </Button>
            </div>
          ) : null}
        </div>
      </div>
    );
  }

  /* ==================== 全局流程属性检查器 ==================== */
  if (!selectedNode) {
    const settings = graph.settings;
    const dup = settings.duplicateGuard ?? {
      enabled: false,
      mode: 'UNIQUE_FIELDS' as const,
      uniqueFields: [],
      scopeStatuses: ['RUNNING', 'PASSED', 'AUTO_PASSED'],
      conflictMessage: '已存在冲突的同类申请，请勿重复提交',
    };

    const patchSettings = (p: Partial<typeof settings>) =>
      onGraphChange({ ...graph, settings: { ...settings, ...p } });

    return (
      <div className="flex h-full flex-col overflow-y-auto p-3.5">
        <div className="mb-3 border-b border-border pb-2">
          <div className="text-xs font-semibold text-foreground">全局流程属性</div>
          <div className="text-[11px] text-muted-foreground">未选中节点时配置流程元数据、去重与防重策略</div>
        </div>

        <Accordion type="multiple" defaultValue={['base', 'dedup']}>
          <AccordionItem value="base">
            <AccordionTrigger>基础信息与表单绑定</AccordionTrigger>
            <AccordionContent className="space-y-2.5">
              <div className="space-y-1">
                <label className="text-xs font-medium">流程名称</label>
                <Input value={meta.processName} onChange={(e) => onMetaChange({ processName: e.target.value })} />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">流程编码 (processKey)</label>
                <Input
                  value={meta.processKey}
                  onChange={(e) => onMetaChange({ processKey: e.target.value })}
                  className="font-mono text-xs"
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">所属分类</label>
                <Select
                  value={meta.categoryId ? String(meta.categoryId) : ''}
                  onValueChange={(v) => onMetaChange({ categoryId: Number(v) || undefined })}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="选择分类" />
                  </SelectTrigger>
                  <SelectContent>
                    {flatCats.map((c) => (
                      <SelectItem key={c.id} value={String(c.id)}>
                        {c.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">绑定低代码表单</label>
                <Select
                  value={meta.formId ?? '__NONE__'}
                  onValueChange={(v) => onMetaChange({ formId: v === '__NONE__' ? undefined : v })}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="选择低代码表单" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">不绑定独立表单</SelectItem>
                    {forms.map((f) => (
                      <SelectItem key={f.formId} value={f.formId}>
                        {f.formName} ({f.formKey})
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">关联业务单据类型 (BusinessType)</label>
                <Select
                  value={meta.businessType || '__NONE__'}
                  onValueChange={(v) => onMetaChange({ businessType: v === '__NONE__' ? undefined : v })}
                >
                  <SelectTrigger>
                    <SelectValue placeholder="通用独立审批（无业务回调）" />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__NONE__">通用独立审批</SelectItem>
                    {businessTypes.map((bt) => (
                      <SelectItem key={bt.code} value={bt.code}>
                        [{bt.module}] {bt.displayName}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">默认标题模板</label>
                <Input
                  value={settings.titleTemplate}
                  onChange={(e) => patchSettings({ titleTemplate: e.target.value })}
                  placeholder="{starterName}-{processName}-{date}"
                />
              </div>
            </AccordionContent>
          </AccordionItem>

          <AccordionItem value="dedup">
            <AccordionTrigger>同人自动去重与撤回策略</AccordionTrigger>
            <AccordionContent className="space-y-3">
              <div className="space-y-1">
                <label className="text-xs font-medium">全流程同人去重策略</label>
                <Select
                  value={settings.dedupMode}
                  onValueChange={(v) => patchSettings({ dedupMode: v as DedupMode })}
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="NONE">不去重（每个节点均人工审批）</SelectItem>
                    <SelectItem value="ADJACENT">仅相邻节点自动跳过</SelectItem>
                    <SelectItem value="KEEP_FIRST">全流程仅首次审批，后续跳过</SelectItem>
                    <SelectItem value="KEEP_LAST">全流程仅末次审批，前面跳过</SelectItem>
                  </SelectContent>
                </Select>
                <p className="text-[11px] text-muted-foreground">注：经办办理节点与强制手写签名节点受保护不会被跳过。</p>
              </div>

              <div className="flex items-center justify-between">
                <span className="text-xs">允许发起人撤回在途流程</span>
                <Switch
                  checked={settings.allowInitiatorWithdraw}
                  onCheckedChange={(c) => patchSettings({ allowInitiatorWithdraw: c })}
                />
              </div>
              <div className="flex items-center justify-between">
                <span className="text-xs">允许人工催办提醒</span>
                <Switch
                  checked={settings.allowUrgentUrge}
                  onCheckedChange={(c) => patchSettings({ allowUrgentUrge: c })}
                />
              </div>
            </AccordionContent>
          </AccordionItem>

          <AccordionItem value="dupguard">
            <AccordionTrigger>防重与日期区间重叠拦截</AccordionTrigger>
            <AccordionContent className="space-y-2.5">
              <div className="flex items-center justify-between">
                <span className="text-xs font-medium">启用提交防重拦截</span>
                <Switch
                  checked={Boolean(dup.enabled)}
                  onCheckedChange={(c) => patchSettings({ duplicateGuard: { ...dup, enabled: c } })}
                />
              </div>
              {dup.enabled ? (
                <>
                  <div className="space-y-1">
                    <label className="text-xs font-medium">拦截模式</label>
                    <Select
                      value={dup.mode}
                      onValueChange={(v) =>
                        patchSettings({
                          duplicateGuard: { ...dup, mode: v as 'UNIQUE_FIELDS' | 'DATE_RANGE_OVERLAP' },
                        })
                      }
                    >
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="UNIQUE_FIELDS">唯一字段组合互斥</SelectItem>
                        <SelectItem value="DATE_RANGE_OVERLAP">日期区间重叠拦截（如请假/出差）</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                  {dup.mode === 'UNIQUE_FIELDS' ? (
                    <div className="space-y-1">
                      <label className="text-xs font-medium">互斥校验字段</label>
                      <MultiSelect
                        options={fieldOptions}
                        value={dup.uniqueFields}
                        onChange={(vals) => patchSettings({ duplicateGuard: { ...dup, uniqueFields: vals } })}
                      />
                    </div>
                  ) : (
                    <div className="space-y-1">
                      <label className="text-xs font-medium">日期区间字段</label>
                      <Select
                        value={dup.dateRangeField ?? ''}
                        onValueChange={(v) => patchSettings({ duplicateGuard: { ...dup, dateRangeField: v } })}
                      >
                        <SelectTrigger>
                          <SelectValue placeholder="选择日期区间字段" />
                        </SelectTrigger>
                        <SelectContent>
                          {fieldOptions.map((fo) => (
                            <SelectItem key={fo.value} value={fo.value}>
                              {fo.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                  )}
                  <div className="space-y-1">
                    <label className="text-xs font-medium">冲突拦截提示语</label>
                    <Input
                      value={dup.conflictMessage}
                      onChange={(e) => patchSettings({ duplicateGuard: { ...dup, conflictMessage: e.target.value } })}
                    />
                  </div>
                </>
              ) : null}
            </AccordionContent>
          </AccordionItem>
        </Accordion>
      </div>
    );
  }

  /* ==================== 13 类节点属性检查器 ==================== */
  const cfg = selectedNode.config ?? {};
  const nodeMeta = NODE_META_MAP[selectedNode.type];
  const currentSource =
    selectedNode.type === 'HANDLING'
      ? (cfg.handlerSource ?? 'SPECIFIED_USERS')
      : (cfg.approverSource ?? 'DEPT_MANAGER');

  const setSource = (src: ApproverSource) =>
    selectedNode.type === 'HANDLING'
      ? updateConfig({ handlerSource: src })
      : updateConfig({ approverSource: src });

  const renderAssigneeConfig = () => (
    <div className="space-y-2.5">
      <div className="space-y-1">
        <label className="text-xs font-medium">
          {selectedNode.type === 'HANDLING' ? '办理人来源' : selectedNode.type === 'CC' ? '抄送人来源' : '审批人来源'}
        </label>
        <Select value={currentSource} onValueChange={(v) => setSource(v as ApproverSource)}>
          <SelectTrigger>
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {APPROVER_SOURCE_OPTIONS.map((opt) => (
              <SelectItem key={opt.value} value={opt.value}>
                {opt.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      {currentSource === 'SPECIFIED_USERS' ? (
        <div className="space-y-1">
          <label className="text-xs font-medium">选择指定人员</label>
          <UnifiedOrgPicker
            mode="user"
            multiple
            value={cfg.approverIds ?? []}
            onChange={(v) => updateConfig({ approverIds: Array.isArray(v) ? v : v ? [v] : [] })}
          />
        </div>
      ) : null}

      {currentSource === 'DEPT' ? (
        <div className="space-y-1">
          <label className="text-xs font-medium">选择指定部门</label>
          <UnifiedOrgPicker
            mode="dept"
            multiple
            value={cfg.deptIds ?? []}
            onChange={(v) => updateConfig({ deptIds: Array.isArray(v) ? v : v ? [v] : [] })}
          />
        </div>
      ) : null}

      {currentSource === 'ROLE' ? (
        <div className="space-y-1">
          <label className="text-xs font-medium">角色编码（逗号分隔）</label>
          <Input
            value={(cfg.roleCodes ?? []).join(',')}
            onChange={(e) =>
              updateConfig({
                roleCodes: e.target.value
                  .split(',')
                  .map((s) => s.trim())
                  .filter(Boolean),
              })
            }
            placeholder="例如：FINANCE_AUDIT,HR_MANAGER"
          />
        </div>
      ) : null}

      {currentSource === 'FORM_DEPT_MANAGER' ? (
        <div className="space-y-1">
          <label className="text-xs font-medium">来源部门表单字段</label>
          <Select value={cfg.formDeptField ?? ''} onValueChange={(v) => updateConfig({ formDeptField: v })}>
            <SelectTrigger>
              <SelectValue placeholder="选择表单中的部门字段" />
            </SelectTrigger>
            <SelectContent>
              {fieldOptions.map((fo) => (
                <SelectItem key={fo.value} value={fo.value}>
                  {fo.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
      ) : null}

      {currentSource === 'FORM_USER_FIELD' ? (
        <div className="space-y-1">
          <label className="text-xs font-medium">来源人员表单字段</label>
          <Select value={cfg.formUserField ?? ''} onValueChange={(v) => updateConfig({ formUserField: v })}>
            <SelectTrigger>
              <SelectValue placeholder="选择表单中的人员字段" />
            </SelectTrigger>
            <SelectContent>
              {fieldOptions.map((fo) => (
                <SelectItem key={fo.value} value={fo.value}>
                  {fo.label}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
      ) : null}

      {currentSource === 'MULTI_LEVEL_MANAGER' ? (
        <div className="space-y-2 rounded-[8px] border border-border bg-muted/20 p-2.5">
          <div className="space-y-1">
            <label className="text-xs font-medium">多级主管封顶方式</label>
            <Select
              value={cfg.escalationStopRule?.mode ?? 'MAX_LEVEL'}
              onValueChange={(v) =>
                updateConfig({
                  escalationStopRule: {
                    ...(cfg.escalationStopRule ?? { mode: 'MAX_LEVEL', maxLevel: 2 }),
                    mode: v as 'MAX_LEVEL' | 'JOB_LEVEL' | 'ROLE' | 'DEPT_DEPTH',
                  },
                })
              }
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="MAX_LEVEL">按向上层级数封顶</SelectItem>
                <SelectItem value="JOB_LEVEL">按目标职级封顶</SelectItem>
                <SelectItem value="ROLE">按目标角色封顶</SelectItem>
                <SelectItem value="DEPT_DEPTH">按距根部门深度封顶</SelectItem>
              </SelectContent>
            </Select>
          </div>
          {(cfg.escalationStopRule?.mode ?? 'MAX_LEVEL') === 'MAX_LEVEL' ? (
            <Input
              type="number"
              min={1}
              max={10}
              value={cfg.escalationStopRule?.maxLevel ?? 2}
              onChange={(e) =>
                updateConfig({
                  escalationStopRule: {
                    ...(cfg.escalationStopRule ?? { mode: 'MAX_LEVEL' }),
                    maxLevel: Number(e.target.value) || 2,
                  },
                })
              }
              placeholder="向上级数（如 2）"
            />
          ) : null}
          {cfg.escalationStopRule?.mode === 'JOB_LEVEL' ? (
            <Input
              type="number"
              value={cfg.escalationStopRule?.stopJobLevel ?? 8}
              onChange={(e) =>
                updateConfig({
                  escalationStopRule: {
                    ...cfg.escalationStopRule!,
                    stopJobLevel: Number(e.target.value) || 8,
                  },
                })
              }
              placeholder="封顶职级数值（如 8）"
            />
          ) : null}
          {cfg.escalationStopRule?.mode === 'ROLE' ? (
            <Input
              value={cfg.escalationStopRule?.stopRoleCode ?? ''}
              onChange={(e) =>
                updateConfig({
                  escalationStopRule: { ...cfg.escalationStopRule!, stopRoleCode: e.target.value },
                })
              }
              placeholder="封顶角色编码（如 VP）"
            />
          ) : null}
          {cfg.escalationStopRule?.mode === 'DEPT_DEPTH' ? (
            <Input
              type="number"
              min={1}
              value={cfg.escalationStopRule?.stopDeptDepth ?? 1}
              onChange={(e) =>
                updateConfig({
                  escalationStopRule: {
                    ...cfg.escalationStopRule!,
                    stopDeptDepth: Number(e.target.value) || 1,
                  },
                })
              }
              placeholder="距根部门深度（1=一级部门）"
            />
          ) : null}
        </div>
      ) : null}

      {currentSource === 'INITIATOR_SELECTED' ? (
        <div className="grid grid-cols-2 gap-2">
          <div className="space-y-1">
            <label className="text-xs font-medium">最少人数</label>
            <Input
              type="number"
              min={1}
              value={cfg.initiatorSelectConfig?.min ?? 1}
              onChange={(e) =>
                updateConfig({
                  initiatorSelectConfig: {
                    candidateType: 'ALL',
                    candidateIds: [],
                    max: 5,
                    ...(cfg.initiatorSelectConfig ?? {}),
                    min: Number(e.target.value) || 1,
                  },
                })
              }
            />
          </div>
          <div className="space-y-1">
            <label className="text-xs font-medium">最多人数</label>
            <Input
              type="number"
              min={1}
              value={cfg.initiatorSelectConfig?.max ?? 5}
              onChange={(e) =>
                updateConfig({
                  initiatorSelectConfig: {
                    candidateType: 'ALL',
                    candidateIds: [],
                    min: 1,
                    ...(cfg.initiatorSelectConfig ?? {}),
                    max: Number(e.target.value) || 5,
                  },
                })
              }
            />
          </div>
        </div>
      ) : null}
    </div>
  );

  return (
    <div className="flex h-full flex-col overflow-y-auto p-3.5">
      <div className="mb-3 flex items-center justify-between border-b border-border pb-2">
        <div className="min-w-0">
          <div className="truncate text-xs font-semibold text-foreground">{selectedNode.title}</div>
          <div className="font-mono text-[10px] text-muted-foreground">{selectedNode.id}</div>
        </div>
        <Badge tone="neutral" className="h-5 text-[10px]">
          {nodeMeta.label}
        </Badge>
      </div>

      <div className="mb-3 space-y-1">
        <label className="text-xs font-medium">节点名称</label>
        <Input value={selectedNode.title} onChange={(e) => updateNode({ title: e.target.value })} />
      </div>

      {selectedNode.type === 'APPROVAL' ? (
        <Accordion type="multiple" defaultValue={['assignee', 'security']}>
          <AccordionItem value="assignee">
            <AccordionTrigger>审批人与签审方式</AccordionTrigger>
            <AccordionContent className="space-y-3">
              {renderAssigneeConfig()}
              <div className="space-y-1">
                <label className="text-xs font-medium">签审模式</label>
                <Select value={cfg.signMode ?? 'SINGLE'} onValueChange={(v) => updateConfig({ signMode: v as SignMode })}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {SIGN_MODE_OPTIONS.map((o) => (
                      <SelectItem key={o.value} value={o.value}>
                        {o.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              {cfg.signMode === 'PERCENT' ? (
                <div className="space-y-1">
                  <label className="text-xs font-medium">通过比例阈值 (%)</label>
                  <Input
                    type="number"
                    min={1}
                    max={100}
                    value={cfg.passPercent ?? 60}
                    onChange={(e) => updateConfig({ passPercent: Number(e.target.value) || 60 })}
                  />
                </div>
              ) : null}
              {cfg.signMode === 'WEIGHT' ? (
                <div className="space-y-1">
                  <label className="text-xs font-medium">通过权重阈值</label>
                  <Input
                    type="number"
                    step="0.5"
                    value={cfg.weightConfig?.passWeight ?? 2}
                    onChange={(e) =>
                      updateConfig({
                        weightConfig: {
                          mode: 'HR_JOB_LEVEL',
                          customWeights: [],
                          ...(cfg.weightConfig ?? {}),
                          passWeight: Number(e.target.value) || 1,
                        },
                      })
                    }
                  />
                </div>
              ) : null}
              <div className="grid grid-cols-2 gap-2">
                <div className="space-y-1">
                  <label className="text-xs font-medium">审批人为空时</label>
                  <Select
                    value={
                      ['ESCALATE_ADMIN', 'FALLBACK_ADMIN', 'ASSIGN_ADMIN'].includes(String(cfg.emptyAssigneePolicy ?? ''))
                        ? 'TRANSFER_ADMIN'
                        : (cfg.emptyAssigneePolicy ?? 'BLOCK')
                    }
                    onValueChange={(v) => updateConfig({ emptyAssigneePolicy: v as 'BLOCK' | 'AUTO_PASS' | 'TRANSFER_ADMIN' })}
                  >
                    <SelectTrigger className="h-8 text-xs">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="BLOCK">阻断提交</SelectItem>
                      <SelectItem value="AUTO_PASS">自动通过</SelectItem>
                      <SelectItem value="TRANSFER_ADMIN">转流程管理员</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
                <div className="space-y-1">
                  <label className="text-xs font-medium">发起人自审策略</label>
                  <Select
                    value={cfg.selfApprovalPolicy ?? 'ALLOW'}
                    onValueChange={(v) => updateConfig({ selfApprovalPolicy: v as 'ALLOW' | 'AUTO_PASS' | 'ESCALATE_LEADER' })}
                  >
                    <SelectTrigger className="h-8 text-xs">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALLOW">允许自审</SelectItem>
                      <SelectItem value="AUTO_PASS">自动通过</SelectItem>
                      <SelectItem value="ESCALATE_LEADER">自动转上级</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>
            </AccordionContent>
          </AccordionItem>

          <AccordionItem value="security">
            <AccordionTrigger>高敏电子签名与二次核验</AccordionTrigger>
            <AccordionContent className="space-y-2.5">
              <div className="flex items-center justify-between">
                <span className="text-xs">强制手写电子签名</span>
                <Switch
                  checked={Boolean(cfg.verification?.requireSignature)}
                  onCheckedChange={(c) =>
                    updateConfig({
                      verification: {
                        allowReuseSignature: true,
                        secondaryAuth: 'NONE',
                        ...(cfg.verification ?? {}),
                        requireSignature: c,
                      },
                    })
                  }
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium">二次身份核验方式</label>
                <Select
                  value={cfg.verification?.secondaryAuth ?? 'NONE'}
                  onValueChange={(v) =>
                    updateConfig({
                      verification: {
                        requireSignature: false,
                        allowReuseSignature: true,
                        ...(cfg.verification ?? {}),
                        secondaryAuth: v as 'NONE' | 'PASSWORD' | 'SMS_OTP' | 'TOTP',
                      },
                    })
                  }
                >
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="NONE">不启用</SelectItem>
                    <SelectItem value="PASSWORD">登录密码核验</SelectItem>
                    <SelectItem value="SMS_OTP">短信 6 位 OTP 验证码</SelectItem>
                    <SelectItem value="TOTP">TOTP 动态口令</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </AccordionContent>
          </AccordionItem>

          <AccordionItem value="actions">
            <AccordionTrigger>驳回重算与操作权限</AccordionTrigger>
            <AccordionContent className="space-y-2">
              {(
                [
                  ['allowReject', '允许驳回/退回'],
                  ['recalculateOnRoutingFieldChange', '重提关键路由字段变化强制重算分支'],
                  ['allowTransfer', '允许转办'],
                  ['allowConsult', '允许委派征询'],
                  ['allowAddSign', '允许加签'],
                  ['allowRemoveSign', '允许减签'],
                  ['commentRequiredOnApprove', '同意时必填审批意见'],
                ] as const
              ).map(([key, label]) => (
                <div key={key} className="flex items-center justify-between text-xs">
                  <span>{label}</span>
                  <Switch
                    checked={Boolean(cfg.actions?.[key] ?? (key !== 'commentRequiredOnApprove'))}
                    onCheckedChange={(c) =>
                      updateConfig({
                        actions: {
                          allowReject: true,
                          rejectStrategies: ['TO_INITIATOR', 'TO_PREVIOUS_NODE', 'TO_SPECIFIED_NODE', 'RETURN_TO_CURRENT', 'TERMINATE'],
                          recalculateOnRoutingFieldChange: true,
                          allowTransfer: true,
                          allowConsult: true,
                          allowAddSign: true,
                          allowRemoveSign: true,
                          commentRequiredOnApprove: false,
                          commentRequiredOnReject: true,
                          ...(cfg.actions ?? {}),
                          [key]: c,
                        },
                      })
                    }
                  />
                </div>
              ))}
            </AccordionContent>
          </AccordionItem>

          <AccordionItem value="sla">
            <AccordionTrigger>SLA 超时时限与动作</AccordionTrigger>
            <AccordionContent className="space-y-2.5">
              <div className="flex items-center justify-between text-xs">
                <span>启用节点超时监控</span>
                <Switch
                  checked={Boolean(cfg.sla?.enabled)}
                  onCheckedChange={(c) =>
                    updateConfig({
                      sla: {
                        durationMinutes: 1440,
                        calendarMode: 'NATURAL',
                        timeoutAction: 'NOTIFY',
                        ...(cfg.sla ?? {}),
                        enabled: c,
                      },
                    })
                  }
                />
              </div>
              {cfg.sla?.enabled ? (
                <>
                  <div className="grid grid-cols-2 gap-2">
                    <div className="space-y-1">
                      <label className="text-xs">时限（分钟）</label>
                      <Input
                        type="number"
                        min={5}
                        value={cfg.sla.durationMinutes}
                        onChange={(e) =>
                          updateConfig({ sla: { ...cfg.sla!, durationMinutes: Number(e.target.value) || 60 } })
                        }
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs">计时日历</label>
                      <Select
                        value={cfg.sla.calendarMode}
                        onValueChange={(v) =>
                          updateConfig({ sla: { ...cfg.sla!, calendarMode: v as 'NATURAL' | 'WORKDAY' } })
                        }
                      >
                        <SelectTrigger className="h-8 text-xs">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="NATURAL">自然时</SelectItem>
                          <SelectItem value="WORKDAY">企业工作日历</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs">超时动作</label>
                    <Select
                      value={cfg.sla.timeoutAction}
                      onValueChange={(v) =>
                        updateConfig({
                          sla: {
                            ...cfg.sla!,
                            timeoutAction: v as 'NOTIFY' | 'AUTO_PASS' | 'AUTO_REJECT' | 'ESCALATE',
                          },
                        })
                      }
                    >
                      <SelectTrigger>
                        <SelectValue />
                      </SelectTrigger>
                      <SelectContent>
                        <SelectItem value="NOTIFY">仅发送超时提醒</SelectItem>
                        <SelectItem value="ESCALATE">按 SLA 升级链自动升级</SelectItem>
                        <SelectItem value="AUTO_PASS">自动通过</SelectItem>
                        <SelectItem value="AUTO_REJECT">自动驳回</SelectItem>
                      </SelectContent>
                    </Select>
                  </div>
                </>
              ) : null}
            </AccordionContent>
          </AccordionItem>
        </Accordion>
      ) : null}

      {selectedNode.type === 'HANDLING' ? (
        <div className="space-y-3">
          {renderAssigneeConfig()}
          <div className="space-y-1">
            <label className="text-xs font-medium">办理必填表单字段</label>
            <MultiSelect
              options={fieldOptions}
              value={cfg.requiredFields ?? []}
              onChange={(vals) => updateConfig({ requiredFields: vals })}
            />
          </div>
          <div className="space-y-1">
            <label className="text-xs font-medium">回单 / 凭证提示</label>
            <Input
              value={cfg.voucherHint ?? ''}
              onChange={(e) => updateConfig({ voucherHint: e.target.value })}
              placeholder="例如：请上传银行回单截图"
            />
          </div>
          <div className="flex items-center justify-between text-xs">
            <span>允许经办退回发起人补材料</span>
            <Switch
              checked={cfg.allowReturnForSupplement !== false}
              onCheckedChange={(c) => updateConfig({ allowReturnForSupplement: c })}
            />
          </div>
          <div className="flex items-center justify-between text-xs">
            <span>要求经办人手写签收</span>
            <Switch
              checked={Boolean(cfg.requireSignature)}
              onCheckedChange={(c) => updateConfig({ requireSignature: c })}
            />
          </div>
        </div>
      ) : null}

      {selectedNode.type === 'CC' ? (
        <div className="space-y-3">
          {renderAssigneeConfig()}
          <div className="flex items-center justify-between text-xs">
            <span>允许发起人提交时自选补充抄送人</span>
            <Switch
              checked={Boolean(cfg.allowInitiatorExtraCc)}
              onCheckedChange={(c) => updateConfig({ allowInitiatorExtraCc: c })}
            />
          </div>
        </div>
      ) : null}

      {selectedNode.type === 'EXCLUSIVE_GATEWAY' ||
      selectedNode.type === 'PARALLEL_GATEWAY' ||
      selectedNode.type === 'INCLUSIVE_GATEWAY' ? (
        <div className="space-y-2.5">
          <div className="space-y-1">
            <label className="text-xs font-medium">分支汇聚等待策略</label>
            <Select
              value={cfg.joinStrategy ?? 'ALL'}
              onValueChange={(v) => updateConfig({ joinStrategy: v as 'ALL' | 'ANY' })}
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="ALL">等待全部激活分支汇合</SelectItem>
                <SelectItem value="ANY">任意首个分支到达即放行</SelectItem>
              </SelectContent>
            </Select>
          </div>
          <p className="text-[11px] text-muted-foreground">
            提示：点击画布中的各分支连线（或切换至「条件决策表」标签）即可配置每个分支的流转条件与优先级。
          </p>
        </div>
      ) : null}

      {selectedNode.type === 'TIMER' ? (
        <div className="space-y-3">
          <div className="space-y-1">
            <label className="text-xs font-medium">定时等待模式</label>
            <Select
              value={cfg.timerMode ?? 'RELATIVE'}
              onValueChange={(v) => updateConfig({ timerMode: v as 'RELATIVE' | 'DATE_FIELD' | 'ABSOLUTE' | 'CRON' })}
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="RELATIVE">相对延时等待</SelectItem>
                <SelectItem value="DATE_FIELD">等待至表单指定日期</SelectItem>
                <SelectItem value="ABSOLUTE">绝对时间点</SelectItem>
                <SelectItem value="CRON">Cron 表达式</SelectItem>
              </SelectContent>
            </Select>
          </div>
          {(cfg.timerMode ?? 'RELATIVE') === 'RELATIVE' ? (
            <div className="grid grid-cols-2 gap-2">
              <div className="space-y-1">
                <label className="text-xs">延时（分钟）</label>
                <Input
                  type="number"
                  min={1}
                  value={cfg.delayMinutes ?? 60}
                  onChange={(e) => updateConfig({ delayMinutes: Number(e.target.value) || 60 })}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs">日历模式</label>
                <Select
                  value={cfg.timerCalendarMode ?? 'NATURAL'}
                  onValueChange={(v) => updateConfig({ timerCalendarMode: v as 'NATURAL' | 'WORKDAY' })}
                >
                  <SelectTrigger className="h-8 text-xs">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="NATURAL">自然日</SelectItem>
                    <SelectItem value="WORKDAY">企业工作日</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
          ) : null}
          {cfg.timerMode === 'DATE_FIELD' ? (
            <Input
              value={cfg.targetDateField ?? ''}
              onChange={(e) => updateConfig({ targetDateField: e.target.value })}
              placeholder="表单日期字段 ID"
            />
          ) : null}
          {cfg.timerMode === 'ABSOLUTE' ? (
            <Input
              type="datetime-local"
              value={cfg.absoluteTime ?? ''}
              onChange={(e) => updateConfig({ absoluteTime: e.target.value })}
            />
          ) : null}
          {cfg.timerMode === 'CRON' ? (
            <Input
              value={cfg.cronExpr ?? ''}
              onChange={(e) => updateConfig({ cronExpr: e.target.value })}
              placeholder="0 0 9 * * ?"
              className="font-mono text-xs"
            />
          ) : null}
        </div>
      ) : null}

      {selectedNode.type === 'HTTP_TRIGGER' ? (
        <div className="space-y-2.5">
          <div className="grid grid-cols-[100px_1fr] gap-2">
            <Select
              value={cfg.httpMethod ?? 'POST'}
              onValueChange={(v) => updateConfig({ httpMethod: v as 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE' })}
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="POST">POST</SelectItem>
                <SelectItem value="GET">GET</SelectItem>
                <SelectItem value="PUT">PUT</SelectItem>
                <SelectItem value="PATCH">PATCH</SelectItem>
                <SelectItem value="DELETE">DELETE</SelectItem>
              </SelectContent>
            </Select>
            <Input
              value={cfg.httpUrl ?? ''}
              onChange={(e) => updateConfig({ httpUrl: e.target.value })}
              placeholder="https://api.example.com/hook"
            />
          </div>
          <div className="space-y-1">
            <label className="text-xs font-medium">加密密钥别名（禁止明文凭证）</label>
            <Input
              value={cfg.secretAlias ?? ''}
              onChange={(e) => updateConfig({ secretAlias: e.target.value })}
              placeholder="例如：erp_webhook_token"
              className="font-mono text-xs"
            />
          </div>
          <div className="grid grid-cols-2 gap-2">
            <div className="space-y-1">
              <label className="text-xs">执行模式</label>
              <Select
                value={cfg.execMode ?? 'ASYNC'}
                onValueChange={(v) => updateConfig({ execMode: v as 'ASYNC' | 'SYNC' })}
              >
                <SelectTrigger className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ASYNC">异步（推荐）</SelectItem>
                  <SelectItem value="SYNC">同步受限超时</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs">失败策略</label>
              <Select
                value={cfg.failurePolicy ?? 'TO_DLQ'}
                onValueChange={(v) => updateConfig({ failurePolicy: v as 'TO_DLQ' | 'IGNORE' | 'PAUSE' })}
              >
                <SelectTrigger className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="TO_DLQ">入死信队列待重放</SelectItem>
                  <SelectItem value="IGNORE">忽略并继续</SelectItem>
                  <SelectItem value="PAUSE">挂起等待人工介入</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <CodeBlockClean
            title="请求体 JSON 模板"
            language="json"
            editable
            code={cfg.bodyTemplate ?? '{\n  "instanceId": "{{process.instanceId}}"\n}'}
            onChange={(next) => updateConfig({ bodyTemplate: next })}
            maxHeight={180}
          />
        </div>
      ) : null}

      {selectedNode.type === 'SCRIPT' ? (
        <div className="space-y-2.5">
          <div className="space-y-1">
            <label className="text-xs font-medium">输出变量名</label>
            <Input
              value={cfg.outputVariable ?? 'scriptResult'}
              onChange={(e) => updateConfig({ outputVariable: e.target.value })}
              className="font-mono text-xs"
            />
          </div>
          <CodeBlockClean
            title="Groovy 白名单沙箱脚本"
            language="groovy"
            editable
            code={cfg.scriptBody ?? 'return true'}
            onChange={(next) => updateConfig({ scriptBody: next })}
            maxHeight={220}
          />
        </div>
      ) : null}

      {selectedNode.type === 'SUB_PROCESS' ? (
        <div className="space-y-2.5">
          <div className="space-y-1">
            <label className="text-xs font-medium">目标已发布子流程 Key</label>
            <Input
              value={cfg.subProcessKey ?? ''}
              onChange={(e) => updateConfig({ subProcessKey: e.target.value })}
              placeholder="例如：oa_seal_apply"
              className="font-mono text-xs"
            />
          </div>
          <div className="space-y-1">
            <label className="text-xs font-medium">调用模式</label>
            <Select
              value={cfg.subProcessMode ?? 'SYNC'}
              onValueChange={(v) => updateConfig({ subProcessMode: v as 'SYNC' | 'ASYNC' })}
            >
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="SYNC">同步等待子流程完结</SelectItem>
                <SelectItem value="ASYNC">异步触发立即推进</SelectItem>
              </SelectContent>
            </Select>
          </div>
        </div>
      ) : null}

      {selectedNode.type === 'NOTIFICATION' ? (
        <div className="space-y-2.5">
          <div className="space-y-1">
            <label className="text-xs font-medium">推送通道</label>
            <MultiSelect
              options={[
                { value: 'IN_APP', label: '站内信通知' },
                { value: 'BOT_WEBHOOK', label: '群机器人 Webhook' },
                { value: 'EMAIL', label: '邮件通知' },
                { value: 'SMS', label: '短信通知' },
              ]}
              value={cfg.channels ?? ['IN_APP']}
              onChange={(vals) => updateConfig({ channels: vals })}
            />
          </div>
          {(cfg.channels ?? []).includes('BOT_WEBHOOK') ? (
            <div className="grid grid-cols-2 gap-2">
              <div className="space-y-1">
                <label className="text-xs">机器人平台</label>
                <Select
                  value={cfg.botPlatform ?? 'WECOM'}
                  onValueChange={(v) => updateConfig({ botPlatform: v as 'WECOM' | 'DINGTALK' | 'FEISHU' })}
                >
                  <SelectTrigger className="h-8 text-xs">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="WECOM">企业微信群</SelectItem>
                    <SelectItem value="DINGTALK">钉钉群</SelectItem>
                    <SelectItem value="FEISHU">飞书群</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs">加密 Webhook 别名</label>
                <Input
                  value={cfg.botSecretAlias ?? ''}
                  onChange={(e) => updateConfig({ botSecretAlias: e.target.value })}
                  placeholder="finance_bot"
                  className="h-8 font-mono text-xs"
                />
              </div>
            </div>
          ) : null}
          <div className="space-y-1">
            <label className="text-xs font-medium">通知标题模板</label>
            <Input
              value={cfg.templateTitle ?? ''}
              onChange={(e) => updateConfig({ templateTitle: e.target.value })}
              placeholder="{{process.title}} 通知"
            />
          </div>
          <div className="space-y-1">
            <label className="text-xs font-medium">Markdown 内容模板</label>
            <Textarea
              rows={4}
              value={cfg.templateMarkdown ?? ''}
              onChange={(e) => updateConfig({ templateMarkdown: e.target.value })}
              placeholder="支持变量：{{process.title}}、{{starter.name}}、{{form.amount}}"
            />
          </div>
        </div>
      ) : null}
    </div>
  );
}
