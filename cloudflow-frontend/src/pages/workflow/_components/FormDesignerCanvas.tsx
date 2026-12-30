import * as React from 'react';
import {
  IconArrowDown,
  IconArrowUp,
  IconCopy,
  IconPlus,
  IconTrash,
} from '@tabler/icons-react';
import type { FormSchemaFieldNode } from '@/services/workflow/approvals';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { Badge } from '@/components/ui/badge';
import { FORM_FIELD_TYPE_LABELS, labelOf } from '@/lib/enum-labels';
import { cn } from '@/lib/utils';

interface ControlPaletteGroup {
  group: string;
  items: Array<{ type: string; label: string; defaultField: Partial<FormSchemaFieldNode> }>;
}

const CONTROL_PALETTE: ControlPaletteGroup[] = [
  {
    group: '基础输入',
    items: [
      { type: 'text', label: '单行文本', defaultField: { placeholder: '请输入' } },
      { type: 'textarea', label: '多行文本', defaultField: { span: 24, placeholder: '请输入详细说明' } },
      { type: 'rich-text', label: '富文本', defaultField: { span: 24, placeholder: '支持图文与基础排版（DOMPurify 防护）' } },
      { type: 'number', label: '数字输入', defaultField: { placeholder: '0' } },
      { type: 'money', label: '金额输入', defaultField: { placeholder: '0.00', precision: 2 } },
      { type: 'phone', label: '手机号', defaultField: { placeholder: '请输入手机号' } },
      { type: 'email', label: '电子邮箱', defaultField: { placeholder: 'name@company.com' } },
      { type: 'url', label: '链接地址', defaultField: { placeholder: 'https://' } },
      { type: 'password', label: '密码输入', defaultField: { placeholder: '请输入' } },
    ],
  },
  {
    group: '选择与日期',
    items: [
      {
        type: 'select',
        label: '下拉单选',
        defaultField: { options: [{ label: '选项一', value: 'opt_1' }, { label: '选项二', value: 'opt_2' }] },
      },
      {
        type: 'multi-select',
        label: '下拉多选',
        defaultField: { options: [{ label: '标签A', value: 'a' }, { label: '标签B', value: 'b' }] },
      },
      {
        type: 'radio',
        label: '单选框组',
        defaultField: { options: [{ label: '是', value: 'yes' }, { label: '否', value: 'no' }] },
      },
      {
        type: 'checkbox',
        label: '多选框组',
        defaultField: { options: [{ label: '项一', value: '1' }, { label: '项二', value: '2' }] },
      },
      { type: 'switch', label: '开关', defaultField: {} },
      { type: 'date', label: '日期', defaultField: {} },
      { type: 'datetime', label: '日期时间', defaultField: {} },
      { type: 'time', label: '时间', defaultField: {} },
      { type: 'date-range', label: '日期区间', defaultField: {} },
      { type: 'rate', label: '评分', defaultField: { min: 1, max: 5 } },
      { type: 'slider', label: '滑块', defaultField: { min: 0, max: 100 } },
    ],
  },
  {
    group: '组织与引用',
    items: [
      { type: 'user', label: '人员单选', defaultField: { placeholder: '选择成员' } },
      { type: 'user-multi', label: '人员多选', defaultField: { placeholder: '选择多名成员' } },
      { type: 'dept', label: '部门单选', defaultField: { placeholder: '选择部门' } },
      { type: 'dept-multi', label: '部门多选', defaultField: { placeholder: '选择多个部门' } },
    ],
  },
  {
    group: '附件与明细子表',
    items: [
      { type: 'upload-file', label: '附件上传', defaultField: { span: 24 } },
      { type: 'upload-image', label: '图片上传', defaultField: { span: 24 } },
      {
        type: 'sub-table',
        label: '明细子表',
        defaultField: {
          span: 24,
          columns: [
            { id: 'itemName', label: '项目名称', type: 'text' },
            { id: 'amount', label: '金额', type: 'money', precision: 2 },
            { id: 'remark', label: '备注', type: 'text' },
          ],
          summaryColumns: [{ columnId: 'amount', aggregation: 'SUM' }],
          allowAdd: true,
          allowDelete: true,
          allowCopyRow: true,
          allowSort: true,
          maxRows: 100,
        },
      },
    ],
  },
  {
    group: '容器与展示',
    items: [
      { type: 'section', label: '分组容器', defaultField: { span: 24, children: [] } },
      { type: 'divider', label: '分割线', defaultField: { span: 24 } },
      { type: 'description', label: '说明提示', defaultField: { span: 24, description: '请按业务规范如实填写表单内容' } },
      { type: 'formula', label: '计算展示', defaultField: { readonly: true, formula: '' } },
    ],
  },
];

export interface FormDesignerCanvasProps {
  fields: FormSchemaFieldNode[];
  onChange: (next: FormSchemaFieldNode[]) => void;
}

export function FormDesignerCanvas({ fields, onChange }: FormDesignerCanvasProps) {
  const [selectedId, setSelectedId] = React.useState<string | null>(fields[0]?.id ?? null);

  const selectedField = React.useMemo(
    () => fields.find((f) => f.id === selectedId) ?? null,
    [fields, selectedId],
  );

  const addControl = (item: { type: string; label: string; defaultField: Partial<FormSchemaFieldNode> }) => {
    const id = `field_${item.type.replace(/[^a-z0-9]/gi, '_')}_${Date.now().toString(36).slice(-4)}`;
    const nextField: FormSchemaFieldNode = {
      id,
      type: item.type,
      label: item.label,
      required: false,
      readonly: false,
      ...item.defaultField,
    };
    onChange([...fields, nextField]);
    setSelectedId(id);
  };

  const updateSelected = (patch: Partial<FormSchemaFieldNode>) => {
    if (!selectedId) return;
    onChange(fields.map((f) => (f.id === selectedId ? { ...f, ...patch } : f)));
  };

  const moveField = (index: number, delta: -1 | 1) => {
    const target = index + delta;
    if (target < 0 || target >= fields.length) return;
    const copy = [...fields];
    const [removed] = copy.splice(index, 1);
    copy.splice(target, 0, removed);
    onChange(copy);
  };

  const duplicateField = (field: FormSchemaFieldNode) => {
    const clone: FormSchemaFieldNode = {
      ...field,
      id: `${field.id}_copy_${Date.now().toString(36).slice(-3)}`,
      label: `${field.label || field.id}（副本）`,
    };
    onChange([...fields, clone]);
    setSelectedId(clone.id);
  };

  const removeField = (id: string) => {
    onChange(fields.filter((f) => f.id !== id));
    if (selectedId === id) setSelectedId(null);
  };

  return (
    <div className="grid h-full min-h-[520px] grid-cols-1 gap-3 lg:grid-cols-12">
      {/* 左栏：30 控件面板 */}
      <div className="overflow-y-auto rounded-[8px] border border-border bg-card p-3 lg:col-span-3">
        <div className="mb-2 text-xs font-semibold text-foreground">控件库（点击添加）</div>
        <div className="space-y-3">
          {CONTROL_PALETTE.map((grp) => (
            <div key={grp.group} className="space-y-1.5">
              <div className="text-[11px] font-medium text-muted-foreground">{grp.group}</div>
              <div className="grid grid-cols-2 gap-1.5">
                {grp.items.map((item) => (
                  <button
                    key={item.type}
                    type="button"
                    onClick={() => addControl(item)}
                    className="flex items-center justify-between rounded-[6px] border border-border bg-slate-50/70 px-2 py-1.5 text-left text-xs text-slate-700 transition-colors hover:border-primary hover:bg-primary/5 hover:text-primary"
                  >
                    <span className="truncate">{item.label}</span>
                    <IconPlus className="size-3 shrink-0 opacity-60" stroke={2} />
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* 中栏：实时画布 */}
      <div className="flex flex-col overflow-hidden rounded-[8px] border border-border bg-slate-50/60 lg:col-span-5">
        <div className="flex items-center justify-between border-b border-border bg-card px-3.5 py-2 text-xs">
          <span className="font-semibold text-foreground">表单结构画布</span>
          <Badge tone="neutral">{fields.length} 个控件</Badge>
        </div>
        <div className="flex-1 space-y-2 overflow-y-auto p-3">
          {fields.length === 0 ? (
            <div className="flex h-48 items-center justify-center rounded-[8px] border border-dashed border-border bg-card text-xs text-muted-foreground">
              从左侧点击任意控件添加到画布
            </div>
          ) : (
            fields.map((field, idx) => {
              const active = field.id === selectedId;
              return (
                <div
                  key={field.id}
                  onClick={() => setSelectedId(field.id)}
                  className={cn(
                    'flex cursor-pointer items-center justify-between gap-2 rounded-[8px] border bg-card px-3 py-2.5 transition-all',
                    active ? 'border-primary ring-2 ring-primary/20' : 'border-border hover:border-slate-300',
                  )}
                >
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-1.5">
                      <span className="truncate text-[13px] font-medium text-foreground">
                        {field.label || field.id}
                      </span>
                      {field.required ? <span className="text-rose-500">*</span> : null}
                      <Badge tone="neutral">{labelOf(field.type || 'text', FORM_FIELD_TYPE_LABELS)}</Badge>
                    </div>
                    <div className="mt-0.5 truncate text-[11px] text-slate-400">
                      字段键：{field.id}
                      {field.placeholder ? ` · ${field.placeholder}` : ''}
                    </div>
                  </div>
                  <div className="flex shrink-0 items-center gap-0.5">
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      disabled={idx === 0}
                      onClick={(e) => {
                        e.stopPropagation();
                        moveField(idx, -1);
                      }}
                    >
                      <IconArrowUp className="size-3.5" stroke={1.75} />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      disabled={idx === fields.length - 1}
                      onClick={(e) => {
                        e.stopPropagation();
                        moveField(idx, 1);
                      }}
                    >
                      <IconArrowDown className="size-3.5" stroke={1.75} />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      onClick={(e) => {
                        e.stopPropagation();
                        duplicateField(field);
                      }}
                    >
                      <IconCopy className="size-3.5" stroke={1.75} />
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      onClick={(e) => {
                        e.stopPropagation();
                        removeField(field.id);
                      }}
                    >
                      <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                    </Button>
                  </div>
                </div>
              );
            })
          )}
        </div>
      </div>

      {/* 右栏：字段属性配置 */}
      <div className="overflow-y-auto rounded-[8px] border border-border bg-card p-3.5 lg:col-span-4">
        <div className="mb-3 text-xs font-semibold text-foreground">控件属性</div>
        {!selectedField ? (
          <div className="py-10 text-center text-xs text-muted-foreground">
            点击中间画布中的控件以配置属性
          </div>
        ) : (
          <div className="space-y-3 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">字段标题</label>
              <Input
                value={selectedField.label ?? ''}
                onChange={(e) => updateSelected({ label: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">字段标识（ID）</label>
              <Input
                value={selectedField.id}
                onChange={(e) => {
                  const nextId = e.target.value.trim() || selectedField.id;
                  onChange(fields.map((f) => (f.id === selectedField.id ? { ...f, id: nextId } : f)));
                  setSelectedId(nextId);
                }}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">占位提示</label>
              <Input
                value={selectedField.placeholder ?? ''}
                onChange={(e) => updateSelected({ placeholder: e.target.value })}
              />
            </div>
            <div className="flex items-center justify-between rounded-[6px] border border-border/80 px-2.5 py-2">
              <span className="font-medium text-foreground">必填项</span>
              <Switch
                checked={Boolean(selectedField.required)}
                onCheckedChange={(checked) => updateSelected({ required: checked })}
              />
            </div>
            <div className="flex items-center justify-between rounded-[6px] border border-border/80 px-2.5 py-2">
              <span className="font-medium text-foreground">默认只读</span>
              <Switch
                checked={Boolean(selectedField.readonly)}
                onCheckedChange={(checked) => updateSelected({ readonly: checked })}
              />
            </div>
            <div className="flex items-center justify-between rounded-[6px] border border-border/80 px-2.5 py-2">
              <span className="font-medium text-foreground">整行展示</span>
              <Switch
                checked={selectedField.span === 24}
                onCheckedChange={(checked) => updateSelected({ span: checked ? 24 : 12 })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">显示条件表达式（可选）</label>
              <Input
                value={selectedField.visibleExpr ?? selectedField.visibleWhen ?? ''}
                placeholder="例：${amount} > 1000"
                onChange={(e) => updateSelected({ visibleExpr: e.target.value || undefined })}
              />
            </div>

            {selectedField.type === 'formula' || selectedField.type === 'money' || selectedField.type === 'number' || selectedField.type === 'amount' ? (
              <div className="space-y-2 rounded-[6px] border border-border/80 p-2.5">
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">小数精度（0~18）</label>
                  <Input
                    type="number"
                    min={0}
                    max={18}
                    value={selectedField.precision ?? (selectedField.type === 'money' || selectedField.type === 'amount' ? 2 : '')}
                    onChange={(e) => {
                      const raw = e.target.value.trim();
                      updateSelected({ precision: raw === '' ? undefined : Math.min(18, Math.max(0, Math.round(Number(raw) || 0))) });
                    }}
                  />
                </div>
                {selectedField.type === 'formula' ? (
                  <div className="space-y-1">
                    <label className="font-medium text-muted-foreground">计算公式（高精度 Decimal）</label>
                    <Input
                      value={selectedField.formula ?? ''}
                      placeholder="例：SUM(items.amount) 或 ${qty} * ${price}"
                      onChange={(e) => updateSelected({ formula: e.target.value })}
                    />
                  </div>
                ) : null}
              </div>
            ) : null}

            {['select', 'multi-select', 'radio', 'checkbox'].includes(selectedField.type || '') ? (
              <div className="space-y-1.5 rounded-[6px] border border-border/80 p-2.5">
                <div className="flex items-center justify-between">
                  <span className="font-medium text-foreground">静态选项列表</span>
                  <Button
                    type="button"
                    variant="ghost"
                    size="xs"
                    onClick={() => {
                      const opts = selectedField.options ?? [];
                      updateSelected({
                        options: [...opts, { label: `选项${opts.length + 1}`, value: `opt_${opts.length + 1}` }],
                      });
                    }}
                  >
                    <IconPlus className="size-3" stroke={2} />
                    <span>添加</span>
                  </Button>
                </div>
                {(selectedField.options ?? []).map((opt, i) => (
                  <div key={i} className="flex items-center gap-1.5">
                    <Input
                      value={opt.label ?? ''}
                      placeholder="显示名"
                      onChange={(e) => {
                        const opts = [...(selectedField.options ?? [])];
                        opts[i] = { ...opts[i], label: e.target.value };
                        updateSelected({ options: opts });
                      }}
                    />
                    <Input
                      value={opt.value ?? ''}
                      placeholder="值"
                      onChange={(e) => {
                        const opts = [...(selectedField.options ?? [])];
                        opts[i] = { ...opts[i], value: e.target.value };
                        updateSelected({ options: opts });
                      }}
                    />
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-xs"
                      onClick={() => {
                        const opts = (selectedField.options ?? []).filter((_, idx) => idx !== i);
                        updateSelected({ options: opts });
                      }}
                    >
                      <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                    </Button>
                  </div>
                ))}
              </div>
            ) : null}

            {selectedField.type === 'sub-table' ? (
              <div className="space-y-1.5 rounded-[6px] border border-border/80 p-2.5">
                <div className="flex items-center justify-between">
                  <span className="font-medium text-foreground">明细子表列配置</span>
                  <Button
                    type="button"
                    variant="ghost"
                    size="xs"
                    onClick={() => {
                      const cols = selectedField.columns ?? [];
                      updateSelected({
                        columns: [
                          ...cols,
                          { id: `col_${cols.length + 1}`, label: `列${cols.length + 1}`, type: 'text' },
                        ],
                      });
                    }}
                  >
                    <IconPlus className="size-3" stroke={2} />
                    <span>加列</span>
                  </Button>
                </div>
                {(selectedField.columns ?? []).map((col, i) => (
                  <div key={i} className="space-y-1 rounded-[6px] border border-border/60 bg-slate-50/50 p-1.5">
                    <div className="flex items-center gap-1.5">
                      <Input
                        value={col.label ?? ''}
                        placeholder="列名"
                        onChange={(e) => {
                          const cols = [...(selectedField.columns ?? [])];
                          cols[i] = { ...cols[i], label: e.target.value };
                          updateSelected({ columns: cols });
                        }}
                      />
                      <Input
                        value={col.id}
                        placeholder="列键"
                        onChange={(e) => {
                          const cols = [...(selectedField.columns ?? [])];
                          cols[i] = { ...cols[i], id: e.target.value };
                          updateSelected({ columns: cols });
                        }}
                      />
                      <Button
                        type="button"
                        variant="ghost"
                        size="icon-xs"
                        onClick={() => {
                          const cols = (selectedField.columns ?? []).filter((_, idx) => idx !== i);
                          const summaries = (selectedField.summaryColumns ?? []).filter((s) => s.columnId !== col.id);
                          updateSelected({ columns: cols, summaryColumns: summaries });
                        }}
                      >
                        <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                      </Button>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <select
                        value={col.type || 'text'}
                        onChange={(e) => {
                          const cols = [...(selectedField.columns ?? [])];
                          const nextType = e.target.value;
                          cols[i] = { ...cols[i], type: nextType };
                          const nextSummaries =
                            nextType === 'money' || nextType === 'number' || nextType === 'amount'
                              ? selectedField.summaryColumns
                              : (selectedField.summaryColumns ?? []).filter((s) => s.columnId !== col.id);
                          updateSelected({ columns: cols, summaryColumns: nextSummaries });
                        }}
                        className="h-7 rounded-[5px] border border-border bg-card px-2 text-[11px] text-foreground"
                      >
                        <option value="text">文本</option>
                        <option value="number">数字</option>
                        <option value="money">金额</option>
                        <option value="date">日期</option>
                        <option value="select">下拉</option>
                        <option value="switch">开关</option>
                        <option value="employee">人员</option>
                        <option value="dept">部门</option>
                      </select>
                      {['number', 'money', 'amount'].includes((col.type || '').toLowerCase()) ? (
                        <select
                          value={(selectedField.summaryColumns ?? []).find((s) => s.columnId === col.id)?.aggregation ?? ''}
                          onChange={(e) => {
                            const agg = e.target.value as '' | 'SUM' | 'COUNT' | 'AVG';
                            const rest = (selectedField.summaryColumns ?? []).filter((s) => s.columnId !== col.id);
                            updateSelected({
                              summaryColumns: agg ? [...rest, { columnId: col.id, aggregation: agg }] : rest,
                            });
                          }}
                          className="h-7 rounded-[5px] border border-border bg-card px-2 text-[11px] text-foreground"
                        >
                          <option value="">不合计</option>
                          <option value="SUM">求和 (SUM)</option>
                          <option value="AVG">均值 (AVG)</option>
                          <option value="COUNT">计数 (COUNT)</option>
                        </select>
                      ) : null}
                    </div>
                  </div>
                ))}
              </div>
            ) : null}
          </div>
        )}
      </div>
    </div>
  );
}
