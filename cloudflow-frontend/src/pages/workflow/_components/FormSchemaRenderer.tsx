import * as React from 'react';
import { IconPaperclip, IconPlus, IconTrash, IconUpload } from '@tabler/icons-react';
import type { FormSchemaFieldNode } from '@/services/workflow/approvals';
import { uploadWorkflowFormFile } from '@/services/workflow/launch';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import { Badge } from '@/components/ui/badge';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';

export function extractSchemaFields(
  raw?: FormSchemaFieldNode[] | { fields?: FormSchemaFieldNode[] } | string | null,
): FormSchemaFieldNode[] {
  if (!raw) return [];
  if (typeof raw === 'string') {
    try {
      const parsed = JSON.parse(raw) as unknown;
      if (Array.isArray(parsed)) return parsed as FormSchemaFieldNode[];
      if (parsed && typeof parsed === 'object' && Array.isArray((parsed as { fields?: unknown }).fields)) {
        return (parsed as { fields: FormSchemaFieldNode[] }).fields;
      }
      return [];
    } catch {
      return [];
    }
  }
  if (Array.isArray(raw)) return raw;
  if (Array.isArray(raw.fields)) return raw.fields;
  return [];
}

export function flattenSchemaLeafFields(nodes: FormSchemaFieldNode[]): FormSchemaFieldNode[] {
  const result: FormSchemaFieldNode[] = [];
  for (const node of nodes) {
    if (!node) continue;
    const t = (node.type || 'text').toLowerCase();
    if ((t === 'grid' || t === 'row' || t === 'section' || t === 'card' || t === 'group') && Array.isArray(node.children)) {
      result.push(...flattenSchemaLeafFields(node.children));
    } else if (node.id && t !== 'divider' && t !== 'description' && t !== 'alert') {
      result.push(node);
    }
  }
  return result;
}

export function formatFieldDisplayValue(value: unknown, field?: FormSchemaFieldNode): string {
  if (value === null || value === undefined || value === '') return '-';
  if (typeof value === 'boolean') return value ? '是' : '否';
  if (Array.isArray(value)) {
    if (value.length === 0) return '-';
    return value
      .map((item) => {
        if (item && typeof item === 'object') {
          const obj = item as Record<string, unknown>;
          return String(obj.fileName ?? obj.label ?? obj.name ?? JSON.stringify(obj));
        }
        const opt = field?.options?.find((o) => String(o.value) === String(item));
        return opt?.label ?? String(item);
      })
      .join('、');
  }
  if (typeof value === 'object') {
    const obj = value as Record<string, unknown>;
    if ('start' in obj || 'end' in obj) {
      return `${String(obj.start ?? '')} ~ ${String(obj.end ?? '')}`;
    }
    return JSON.stringify(obj);
  }
  const opt = field?.options?.find((o) => String(o.value) === String(value));
  return opt?.label ?? String(value);
}

export interface FormSchemaRendererProps {
  fields?: FormSchemaFieldNode[] | { fields?: FormSchemaFieldNode[] } | string | null;
  value: Record<string, unknown>;
  onChange?: (next: Record<string, unknown>) => void;
  readOnly?: boolean;
  editableFields?: string[];
  requiredFields?: string[];
  uploadContext?: { definitionId?: string; draftId?: string; taskId?: string };
  className?: string;
}

export function FormSchemaRenderer({
  fields,
  value,
  onChange,
  readOnly = false,
  editableFields,
  requiredFields,
  uploadContext,
  className,
}: FormSchemaRendererProps) {
  const normalized = React.useMemo(() => extractSchemaFields(fields), [fields]);
  const editableSet = React.useMemo(
    () => (editableFields ? new Set(editableFields) : null),
    [editableFields],
  );
  const requiredSet = React.useMemo(
    () => (requiredFields ? new Set(requiredFields) : null),
    [requiredFields],
  );

  const updateField = (fieldId: string, nextVal: unknown) => {
    if (!onChange) return;
    onChange({ ...value, [fieldId]: nextVal });
  };

  const canEditField = (field: FormSchemaFieldNode): boolean => {
    if (readOnly || field.readonly) return false;
    if (editableSet !== null) return editableSet.has(field.id);
    return true;
  };

  const isRequiredField = (field: FormSchemaFieldNode): boolean => {
    if (requiredSet !== null && requiredSet.has(field.id)) return true;
    return Boolean(field.required);
  };

  const renderFieldControl = (field: FormSchemaFieldNode) => {
    const type = (field.type || 'text').toLowerCase();
    const editable = canEditField(field);
    const val = value[field.id];

    if (type === 'divider') {
      return (
        <div className="col-span-full flex items-center gap-2 py-1">
          <div className="h-px flex-1 bg-border" />
          {field.label ? <span className="text-[11px] font-medium text-muted-foreground">{field.label}</span> : null}
          <div className="h-px flex-1 bg-border" />
        </div>
      );
    }

    if (type === 'description' || type === 'alert' || type === 'static-text') {
      return (
        <div className="col-span-full rounded-[6px] border border-border/80 bg-slate-50 px-3 py-2 text-xs text-muted-foreground">
          {field.description || field.label || field.placeholder}
        </div>
      );
    }

    if (type === 'grid' || type === 'row' || type === 'section' || type === 'card' || type === 'group') {
      const children = field.children ?? [];
      return (
        <div className="col-span-full rounded-[8px] border border-border/80 bg-slate-50/40 p-3">
          {field.label ? (
            <div className="mb-2.5 text-xs font-semibold text-foreground">{field.label}</div>
          ) : null}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            {children.filter((c) => !c.hidden).map((child) => (
              <React.Fragment key={child.id}>{renderWrappedField(child)}</React.Fragment>
            ))}
          </div>
        </div>
      );
    }

    if (type === 'subtable' || type === 'sub-table' || type === 'table' || type === 'detail-table') {
      const cols = field.columns ?? field.children ?? [];
      const rows = Array.isArray(val) ? (val as Array<Record<string, unknown>>) : [];
      return (
        <div className="space-y-2">
          <div className="overflow-x-auto rounded-[6px] border border-border">
            <table className="w-full border-collapse text-left text-xs">
              <thead>
                <tr className="border-b border-border bg-slate-50 text-muted-foreground">
                  <th className="w-10 px-2 py-1.5 text-center">#</th>
                  {cols.map((col) => (
                    <th key={col.id} className="px-2.5 py-1.5 font-medium">
                      {col.label || col.id}
                    </th>
                  ))}
                  {editable ? <th className="w-12 px-2 py-1.5 text-right">操作</th> : null}
                </tr>
              </thead>
              <tbody className="divide-y divide-border/70 bg-card">
                {rows.length === 0 ? (
                  <tr>
                    <td
                      colSpan={cols.length + (editable ? 2 : 1)}
                      className="px-3 py-4 text-center text-muted-foreground"
                    >
                      暂无明细行
                    </td>
                  </tr>
                ) : (
                  rows.map((row, rowIdx) => (
                    <tr key={rowIdx}>
                      <td className="px-2 py-1.5 text-center text-muted-foreground tabular-nums">
                        {rowIdx + 1}
                      </td>
                      {cols.map((col) => (
                        <td key={col.id} className="px-2 py-1.5">
                          {editable ? (
                            <Input
                              type={col.type === 'number' || col.type === 'money' ? 'number' : 'text'}
                              value={row[col.id] === undefined || row[col.id] === null ? '' : String(row[col.id])}
                              onChange={(e) => {
                                const nextRows = [...rows];
                                nextRows[rowIdx] = { ...nextRows[rowIdx], [col.id]: e.target.value };
                                updateField(field.id, nextRows);
                              }}
                              className="h-7 text-xs"
                            />
                          ) : (
                            <span>{formatFieldDisplayValue(row[col.id], col)}</span>
                          )}
                        </td>
                      ))}
                      {editable ? (
                        <td className="px-2 py-1.5 text-right">
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-xs"
                            onClick={() => {
                              const nextRows = rows.filter((_, i) => i !== rowIdx);
                              updateField(field.id, nextRows);
                            }}
                          >
                            <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                          </Button>
                        </td>
                      ) : null}
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
          {editable ? (
            <Button
              type="button"
              variant="outline"
              size="xs"
              onClick={() => {
                const emptyRow: Record<string, unknown> = {};
                for (const col of cols) emptyRow[col.id] = '';
                updateField(field.id, [...rows, emptyRow]);
              }}
            >
              <IconPlus className="size-3" stroke={2} />
              <span>新增明细行</span>
            </Button>
          ) : null}
        </div>
      );
    }

    if (!editable) {
      if (type === 'upload-file' || type === 'upload-image' || type === 'file' || type === 'image') {
        const files = Array.isArray(val) ? (val as Array<Record<string, unknown>>) : [];
        return (
          <div className="space-y-1">
            {files.length === 0 ? (
              <div className="min-h-8 rounded-[6px] border border-border/70 bg-slate-50/70 px-2.5 py-1.5 text-[13px] text-muted-foreground">
                -
              </div>
            ) : (
              files.map((f, idx) => (
                <div
                  key={idx}
                  className="flex items-center gap-1.5 rounded-[6px] border border-border/70 bg-slate-50 px-2.5 py-1 text-xs"
                >
                  <IconPaperclip className="size-3.5 text-primary" stroke={1.75} />
                  <span className="truncate">{String(f.fileName ?? f.name ?? f)}</span>
                </div>
              ))
            )}
          </div>
        );
      }
      return (
        <div className="min-h-8 rounded-[6px] border border-border/70 bg-slate-50/70 px-2.5 py-1.5 text-[13px] text-foreground break-words">
          {formatFieldDisplayValue(val, field)}
        </div>
      );
    }

    if (type === 'textarea') {
      return (
        <Textarea
          rows={3}
          placeholder={field.placeholder || `请输入${field.label || ''}`}
          value={val === undefined || val === null ? '' : String(val)}
          onChange={(e) => updateField(field.id, e.target.value)}
        />
      );
    }

    if (type === 'number' || type === 'money' || type === 'amount' || type === 'slider' || type === 'rate') {
      return (
        <Input
          type="number"
          min={field.min}
          max={field.max}
          placeholder={field.placeholder || (type === 'money' ? '请输入金额' : '请输入数值')}
          value={val === undefined || val === null ? '' : String(val)}
          onChange={(e) => {
            const rawStr = e.target.value;
            updateField(field.id, rawStr === '' ? '' : Number(rawStr));
          }}
        />
      );
    }

    if (type === 'switch' || type === 'boolean') {
      return (
        <div className="flex h-8 items-center gap-2">
          <Switch checked={Boolean(val)} onCheckedChange={(checked) => updateField(field.id, checked)} />
          <span className="text-xs text-muted-foreground">{Boolean(val) ? '已开启' : '已关闭'}</span>
        </div>
      );
    }

    if (type === 'select' || type === 'radio') {
      const options = field.options ?? [];
      const currentVal = val === undefined || val === null ? '' : String(val);
      return (
        <Select
          value={currentVal}
          onValueChange={(next) => updateField(field.id, next ?? '')}
        >
          <SelectTrigger className="w-full">
            <SelectValue placeholder={field.placeholder || `请选择${field.label || ''}`} />
          </SelectTrigger>
          <SelectContent>
            {options.map((opt) => {
              const optVal = String(opt.value ?? opt.label ?? '');
              return (
                <SelectItem key={optVal} value={optVal}>
                  {opt.label ?? optVal}
                </SelectItem>
              );
            })}
          </SelectContent>
        </Select>
      );
    }

    if (type === 'multi-select' || type === 'checkbox' || type === 'checkbox-group') {
      const options = field.options ?? [];
      const selected = Array.isArray(val) ? val.map(String) : [];
      return (
        <div className="flex flex-wrap gap-1.5 rounded-[6px] border border-border/80 bg-card p-2">
          {options.length === 0 ? (
            <span className="text-xs text-muted-foreground">未配置选项</span>
          ) : (
            options.map((opt) => {
              const optVal = String(opt.value ?? opt.label ?? '');
              const active = selected.includes(optVal);
              return (
                <button
                  key={optVal}
                  type="button"
                  onClick={() => {
                    const next = active
                      ? selected.filter((v) => v !== optVal)
                      : [...selected, optVal];
                    updateField(field.id, next);
                  }}
                  className={cn(
                    'rounded-[5px] border px-2 py-0.5 text-xs transition-colors',
                    active
                      ? 'border-primary bg-primary/10 font-medium text-primary'
                      : 'border-border bg-slate-50 text-slate-600 hover:bg-slate-100',
                  )}
                >
                  {opt.label ?? optVal}
                </button>
              );
            })
          )}
        </div>
      );
    }

    if (type === 'date' || type === 'datetime' || type === 'time') {
      const htmlType = type === 'datetime' ? 'datetime-local' : type === 'time' ? 'time' : 'date';
      return (
        <Input
          type={htmlType}
          value={val === undefined || val === null ? '' : String(val)}
          onChange={(e) => updateField(field.id, e.target.value)}
        />
      );
    }

    if (type === 'date-range' || type === 'daterange') {
      const rangeVal = (val && typeof val === 'object' ? val : {}) as { start?: string; end?: string };
      return (
        <div className="grid grid-cols-2 gap-2">
          <Input
            type="date"
            value={rangeVal.start ?? ''}
            onChange={(e) => updateField(field.id, { ...rangeVal, start: e.target.value })}
          />
          <Input
            type="date"
            value={rangeVal.end ?? ''}
            onChange={(e) => updateField(field.id, { ...rangeVal, end: e.target.value })}
          />
        </div>
      );
    }

    if (type === 'upload-file' || type === 'upload-image' || type === 'file' || type === 'image') {
      const files = Array.isArray(val) ? (val as Array<Record<string, unknown>>) : [];
      return (
        <div className="space-y-1.5">
          <label className="inline-flex cursor-pointer items-center gap-1.5 rounded-[6px] border border-dashed border-border bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-700 hover:border-primary hover:text-primary">
            <IconUpload className="size-3.5" stroke={1.75} />
            <span>{type.includes('image') ? '上传图片' : '上传附件'}</span>
            <input
              type="file"
              accept={field.accept || (type.includes('image') ? 'image/*' : undefined)}
              className="hidden"
              onChange={async (e) => {
                const file = e.target.files?.[0];
                e.target.value = '';
                if (!file) return;
                try {
                  const meta = await uploadWorkflowFormFile(file, {
                    ...uploadContext,
                    fieldId: field.id,
                  });
                  updateField(field.id, [...files, meta]);
                  toast({ message: `已上传 ${file.name}`, state: 'success' });
                } catch (err) {
                  toast({
                    message: err instanceof Error ? err.message : '附件上传失败',
                    state: 'error',
                  });
                }
              }}
            />
          </label>
          {files.length > 0 ? (
            <div className="space-y-1">
              {files.map((f, idx) => (
                <div
                  key={idx}
                  className="flex items-center justify-between gap-2 rounded-[6px] border border-border/80 bg-card px-2.5 py-1 text-xs"
                >
                  <span className="truncate">{String(f.fileName ?? f.name ?? f)}</span>
                  <button
                    type="button"
                    onClick={() => updateField(field.id, files.filter((_, i) => i !== idx))}
                    className="text-slate-400 hover:text-rose-500"
                  >
                    <IconTrash className="size-3.5" stroke={1.75} />
                  </button>
                </div>
              ))}
            </div>
          ) : null}
        </div>
      );
    }

    return (
      <Input
        type={type === 'email' ? 'email' : type === 'password' ? 'password' : type === 'color' ? 'color' : 'text'}
        placeholder={field.placeholder || `请输入${field.label || ''}`}
        value={val === undefined || val === null ? '' : String(val)}
        onChange={(e) => updateField(field.id, e.target.value)}
      />
    );
  };

  const renderWrappedField = (field: FormSchemaFieldNode) => {
    const type = (field.type || 'text').toLowerCase();
    const isFullRow =
      field.span === 24 ||
      type === 'textarea' ||
      type === 'subtable' ||
      type === 'sub-table' ||
      type === 'table' ||
      type === 'detail-table' ||
      type === 'divider' ||
      type === 'description' ||
      type === 'alert' ||
      type === 'grid' ||
      type === 'row' ||
      type === 'section' ||
      type === 'card' ||
      type === 'group';

    if (
      type === 'divider' ||
      type === 'description' ||
      type === 'alert' ||
      type === 'grid' ||
      type === 'row' ||
      type === 'section' ||
      type === 'card' ||
      type === 'group'
    ) {
      return renderFieldControl(field);
    }

    return (
      <div className={cn('space-y-1 text-xs', isFullRow && 'sm:col-span-2')}>
        <label className="flex items-center gap-1 font-medium text-muted-foreground">
          <span>{field.label || field.id}</span>
          {isRequiredField(field) ? <span className="text-rose-500">*</span> : null}
          {field.maskRule ? <Badge tone="neutral">{field.maskRule}</Badge> : null}
        </label>
        {renderFieldControl(field)}
      </div>
    );
  };

  if (normalized.length === 0) {
    const entries = Object.entries(value ?? {});
    if (entries.length === 0) {
      return (
        <div className="py-6 text-center text-xs text-muted-foreground">
          当前表单暂无可展示字段
        </div>
      );
    }
    return (
      <div className={cn('grid grid-cols-1 gap-2.5 sm:grid-cols-2', className)}>
        {entries.map(([k, v]) => (
          <div
            key={k}
            className="rounded-[6px] border border-border/70 bg-slate-50/70 px-2.5 py-2 text-xs"
          >
            <div className="text-[11px] text-muted-foreground">{k}</div>
            <div className="mt-0.5 break-all text-[13px] font-medium text-foreground">
              {formatFieldDisplayValue(v)}
            </div>
          </div>
        ))}
      </div>
    );
  }

  return (
    <div className={cn('grid grid-cols-1 gap-3 sm:grid-cols-2', className)}>
      {normalized.filter((f) => !f.hidden).map((field) => (
        <React.Fragment key={field.id}>{renderWrappedField(field)}</React.Fragment>
      ))}
    </div>
  );
}
