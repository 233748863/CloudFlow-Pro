import * as React from 'react';
import {
  IconArrowDown,
  IconArrowUp,
  IconCopy,
  IconPaperclip,
  IconPlus,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import type { FormSchemaFieldNode } from '@/services/workflow/approvals';
import { uploadWorkflowFormFile } from '@/services/workflow/launch';
import {
  computeSubtableSummary,
  evaluateFormExpression,
  evaluateSchemaFormula,
  parseDecimalValue,
} from '@/utils/formExpression';
import { sanitizeHTML } from '@/lib/security';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Button } from '@/components/ui/button';
import { Switch } from '@/components/ui/switch';
import { Badge } from '@/components/ui/badge';
import {
  Table,
  TableBody,
  TableCell,
  TableFooter,
  TableHead,
  TableHeader,
  TableRow,
} from '@/components/ui/table';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';

export { computeSubtableSummary, evaluateSchemaFormula };

function isLayoutContainerType(type: string): boolean {
  return ['grid', 'row', 'section', 'card', 'group', 'tabs', 'collapse'].includes(type);
}

function isSubtableType(type: string): boolean {
  return ['subtable', 'sub-table', 'sub_table', 'table', 'detail-table'].includes(type);
}

function isRichTextType(type: string): boolean {
  return ['richtext', 'rich-text', 'rich_text'].includes(type);
}

function isNumericColumnType(type?: string): boolean {
  const t = (type || '').toLowerCase();
  return t === 'number' || t === 'money' || t === 'amount';
}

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
    if (isLayoutContainerType(t) && Array.isArray(node.children)) {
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
  const leafFields = React.useMemo(() => flattenSchemaLeafFields(normalized), [normalized]);
  const declaredFieldIds = React.useMemo(
    () => new Set(leafFields.map((f) => f.id)),
    [leafFields],
  );
  const editableSet = React.useMemo(
    () => (editableFields ? new Set(editableFields) : null),
    [editableFields],
  );
  const requiredSet = React.useMemo(
    () => (requiredFields ? new Set(requiredFields) : null),
    [requiredFields],
  );
  const [richPreviewIds, setRichPreviewIds] = React.useState<Record<string, boolean>>({});

  // 自动计算 formula 字段并同步回表单值（Decimal.js 高精度，无浮点误差）
  const formulaComputedMap = React.useMemo(() => {
    const out: Record<string, string> = {};
    for (const field of leafFields) {
      if (!field.formula) continue;
      const computed = evaluateSchemaFormula(
        field.formula,
        value,
        declaredFieldIds,
        field.precision,
      );
      if (computed !== null) {
        out[field.id] = computed;
      }
    }
    return out;
  }, [declaredFieldIds, leafFields, value]);

  React.useEffect(() => {
    if (readOnly || !onChange) return;
    let changed = false;
    const next: Record<string, unknown> = { ...value };
    for (const [fid, computed] of Object.entries(formulaComputedMap)) {
      if (String(value[fid] ?? '') !== computed) {
        next[fid] = computed;
        changed = true;
      }
    }
    if (changed) {
      onChange(next);
    }
  }, [formulaComputedMap, onChange, readOnly, value]);

  const updateField = (fieldId: string, nextVal: unknown) => {
    if (!onChange) return;
    onChange({ ...value, [fieldId]: nextVal });
  };

  const isFieldVisible = (field: FormSchemaFieldNode): boolean => {
    if (field.hidden) return false;
    const expr = (field.visibleExpr || field.visibleWhen || '').trim();
    if (!expr) return true;
    const res = evaluateFormExpression(expr, value, declaredFieldIds);
    return res.valid ? res.value : true;
  };

  const canEditField = (field: FormSchemaFieldNode): boolean => {
    if (readOnly || field.readonly || field.formula) return false;
    const disabledExpr = (field.disabledExpr || '').trim();
    if (disabledExpr) {
      const res = evaluateFormExpression(disabledExpr, value, declaredFieldIds);
      if (res.valid && res.value) return false;
    }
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

    if (isLayoutContainerType(type)) {
      const children = field.children ?? [];
      return (
        <div className="col-span-full rounded-[8px] border border-border/80 bg-slate-50/40 p-3">
          {field.label ? (
            <div className="mb-2.5 text-xs font-semibold text-foreground">{field.label}</div>
          ) : null}
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            {children.filter(isFieldVisible).map((child) => (
              <React.Fragment key={child.id}>{renderWrappedField(child)}</React.Fragment>
            ))}
          </div>
        </div>
      );
    }

    if (isSubtableType(type)) {
      const cols = field.columns ?? field.children ?? [];
      const rows = Array.isArray(val) ? (val as Array<Record<string, unknown>>) : [];
      const allowAdd = field.allowAdd !== false;
      const allowDelete = field.allowDelete !== false;
      const allowCopyRow = field.allowCopyRow !== false;
      const allowSort = field.allowSort !== false;
      const minRows = field.minRows ?? 0;
      const maxRows = Math.min(500, field.maxRows ?? 100);

      const summaryConfig =
        field.summaryColumns && field.summaryColumns.length > 0
          ? field.summaryColumns
          : cols
              .filter((c) => {
                const ct = (c.type || '').toLowerCase();
                return ct === 'money' || ct === 'amount';
              })
              .map((c) => ({ columnId: c.id, aggregation: 'SUM' as const }));
      const summaryByCol = new Map(summaryConfig.map((s) => [s.columnId, s.aggregation]));
      const hasSummary = summaryByCol.size > 0;

      const updateRows = (nextRows: Array<Record<string, unknown>>) => {
        updateField(field.id, nextRows);
      };

      const moveSubRow = (idx: number, delta: -1 | 1) => {
        const target = idx + delta;
        if (target < 0 || target >= rows.length) return;
        const copy = [...rows];
        const [moved] = copy.splice(idx, 1);
        copy.splice(target, 0, moved);
        updateRows(copy);
      };

      return (
        <div className="space-y-2">
          <div className="overflow-x-auto rounded-[6px] border border-border">
            <Table className="w-full border-collapse text-left text-xs">
              <TableHeader>
                <TableRow className="border-b border-border bg-slate-50 text-muted-foreground">
                  <TableHead scope="col" className="w-10 px-2 py-1.5 text-center">#</TableHead>
                  {cols.map((col) => (
                    <TableHead scope="col" key={col.id} className="px-2.5 py-1.5 font-medium">
                      <span>{col.label || col.id}</span>
                      {col.required ? <span className="ml-0.5 text-rose-500">*</span> : null}
                    </TableHead>
                  ))}
                  {editable ? <TableHead scope="col" className="w-28 px-2 py-1.5 text-right">操作</TableHead> : null}
                </TableRow>
              </TableHeader>
              <TableBody className="divide-y divide-border/70 bg-card">
                {rows.length === 0 ? (
                  <TableRow>
                    <TableCell
                      colSpan={cols.length + (editable ? 2 : 1)}
                      className="px-3 py-4 text-center text-muted-foreground"
                    >
                      {field.emptyText || '暂无明细行'}
                    </TableCell>
                  </TableRow>
                ) : (
                  rows.map((row, rowIdx) => (
                    <TableRow key={String(row._rowId ?? rowIdx)}>
                      <TableCell className="px-2 py-1.5 text-center text-muted-foreground tabular-nums">
                        {rowIdx + 1}
                      </TableCell>
                      {cols.map((col) => {
                        const colType = (col.type || 'text').toLowerCase();
                        const cellVal = row[col.id];
                        const setCellVal = (nextCell: unknown) => {
                          const nextRows = [...rows];
                          nextRows[rowIdx] = { ...nextRows[rowIdx], [col.id]: nextCell };
                          updateRows(nextRows);
                        };
                        return (
                          <TableCell key={col.id} className="px-2 py-1.5">
                            {editable && !col.readonly ? (
                              colType === 'switch' || colType === 'boolean' ? (
                                <Switch checked={Boolean(cellVal)} onCheckedChange={setCellVal} />
                              ) : colType === 'select' && (col.options?.length ?? 0) > 0 ? (
                                <Select
                                  value={cellVal === undefined || cellVal === null ? '' : String(cellVal)}
                                  onValueChange={(next) => setCellVal(next ?? '')}
                                >
                                  <SelectTrigger className="h-7 text-xs">
                                    <SelectValue placeholder="请选择" />
                                  </SelectTrigger>
                                  <SelectContent>
                                    {(col.options ?? []).map((opt) => {
                                      const ov = String(opt.value ?? opt.label ?? '');
                                      return (
                                        <SelectItem key={ov} value={ov}>
                                          {opt.label ?? ov}
                                        </SelectItem>
                                      );
                                    })}
                                  </SelectContent>
                                </Select>
                              ) : colType === 'employee' || colType === 'user' ? (
                                <UnifiedOrgPicker
                                  mode="user"
                                  value={cellVal ? Number(cellVal) : undefined}
                                  onChange={(v) => setCellVal(typeof v === 'number' ? v : '')}
                                  placeholder="选成员"
                                />
                              ) : colType === 'dept' ? (
                                <UnifiedOrgPicker
                                  mode="dept"
                                  value={cellVal ? Number(cellVal) : undefined}
                                  onChange={(v) => setCellVal(typeof v === 'number' ? v : '')}
                                  placeholder="选部门"
                                />
                              ) : (
                                <Input
                                  type={
                                    isNumericColumnType(colType)
                                      ? 'number'
                                      : colType === 'date'
                                        ? 'date'
                                        : 'text'
                                  }
                                  step={colType === 'money' || colType === 'amount' ? '0.01' : 'any'}
                                  value={cellVal === undefined || cellVal === null ? '' : String(cellVal)}
                                  onChange={(e) => setCellVal(e.target.value)}
                                  className="h-7 text-xs tabular-nums"
                                />
                              )
                            ) : (
                              <span className={isNumericColumnType(colType) ? 'tabular-nums' : undefined}>
                                {formatFieldDisplayValue(cellVal, col)}
                              </span>
                            )}
                          </TableCell>
                        );
                      })}
                      {editable ? (
                        <TableCell className="px-2 py-1.5 text-right">
                          <div className="inline-flex items-center gap-0.5">
                            {allowSort ? (
                              <>
                                <Button
                                  type="button"
                                  variant="ghost"
                                  size="icon-xs"
                                  aria-label={`上移第 ${rowIdx + 1} 行`}
                                  disabled={rowIdx === 0}
                                  onClick={() => moveSubRow(rowIdx, -1)}
                                >
                                  <IconArrowUp className="size-3" stroke={1.75} />
                                </Button>
                                <Button
                                  type="button"
                                  variant="ghost"
                                  size="icon-xs"
                                  aria-label={`下移第 ${rowIdx + 1} 行`}
                                  disabled={rowIdx === rows.length - 1}
                                  onClick={() => moveSubRow(rowIdx, 1)}
                                >
                                  <IconArrowDown className="size-3" stroke={1.75} />
                                </Button>
                              </>
                            ) : null}
                            {allowCopyRow && rows.length < maxRows ? (
                              <Button
                                type="button"
                                variant="ghost"
                                size="icon-xs"
                                aria-label={`复制第 ${rowIdx + 1} 行`}
                                onClick={() => {
                                  const clone = { ...row, _rowId: `row_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}` };
                                  const nextRows = [...rows];
                                  nextRows.splice(rowIdx + 1, 0, clone);
                                  updateRows(nextRows);
                                }}
                              >
                                <IconCopy className="size-3" stroke={1.75} />
                              </Button>
                            ) : null}
                            {allowDelete && rows.length > minRows ? (
                              <Button
                                type="button"
                                variant="ghost"
                                size="icon-xs"
                                aria-label={`删除第 ${rowIdx + 1} 行`}
                                onClick={() => updateRows(rows.filter((_, i) => i !== rowIdx))}
                              >
                                <IconTrash className="size-3.5 text-rose-500" stroke={1.75} />
                              </Button>
                            ) : null}
                          </div>
                        </TableCell>
                      ) : null}
                    </TableRow>
                  ))
                )}
              </TableBody>
              {hasSummary ? (
                <TableFooter>
                  <TableRow className="border-t border-border bg-slate-50/90 font-semibold text-foreground">
                    <TableCell className="px-2 py-1.5 text-center text-[11px] text-muted-foreground">合计</TableCell>
                    {cols.map((col) => {
                      const agg = summaryByCol.get(col.id);
                      if (!agg) return <TableCell key={col.id} className="px-2.5 py-1.5" />;
                      const ct = (col.type || '').toLowerCase();
                      const prec =
                        agg === 'COUNT'
                          ? 0
                          : col.precision ?? (ct === 'money' || ct === 'amount' ? 2 : undefined);
                      const sumText = computeSubtableSummary(rows, col.id, agg, prec);
                      const aggLabel = agg === 'SUM' ? '' : agg === 'AVG' ? '均值 ' : '计数 ';
                      return (
                        <TableCell key={col.id} className="px-2.5 py-1.5 tabular-nums">
                          {aggLabel}
                          {ct === 'money' || ct === 'amount' ? `¥${sumText}` : sumText}
                        </TableCell>
                      );
                    })}
                    {editable ? <TableCell className="px-2 py-1.5" /> : null}
                  </TableRow>
                </TableFooter>
              ) : null}
            </Table>
          </div>
          {editable && allowAdd ? (
            <div className="flex items-center justify-between gap-2">
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={rows.length >= maxRows}
                onClick={() => {
                  const emptyRow: Record<string, unknown> = {
                    _rowId: `row_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`,
                  };
                  for (const col of cols) emptyRow[col.id] = col.defaultValue ?? '';
                  updateRows([...rows, emptyRow]);
                }}
              >
                <IconPlus className="size-3" stroke={2} />
                <span>新增明细行</span>
              </Button>
              <span className="text-[11px] text-muted-foreground tabular-nums">
                {rows.length} / {maxRows} 行
              </span>
            </div>
          ) : null}
        </div>
      );
    }

    if (type === 'formula' || field.formula) {
      const displayVal = formulaComputedMap[field.id] ?? (val === undefined || val === null ? '-' : String(val));
      return (
        <div className="flex min-h-8 items-center justify-between rounded-[6px] border border-border/80 bg-slate-50/80 px-2.5 py-1.5 text-[13px] font-medium tabular-nums text-foreground">
          <span>{displayVal}</span>
          <Badge tone="neutral">自动计算</Badge>
        </div>
      );
    }

    if (isRichTextType(type)) {
      const safeHtml = sanitizeHTML(val === undefined || val === null ? '' : String(val));
      if (!editable) {
        return safeHtml ? (
          <div
            className="min-h-12 rounded-[6px] border border-border/70 bg-slate-50/60 px-3 py-2 text-[13px] leading-relaxed text-foreground [&_a]:text-primary [&_a]:underline [&_ol]:list-decimal [&_ol]:pl-5 [&_table]:w-full [&_table]:border-collapse [&_td]:border [&_td]:border-border [&_td]:px-2 [&_td]:py-1 [&_th]:border [&_th]:border-border [&_th]:bg-slate-100 [&_th]:px-2 [&_th]:py-1 [&_ul]:list-disc [&_ul]:pl-5"
            dangerouslySetInnerHTML={{ __html: safeHtml }}
          />
        ) : (
          <div className="min-h-8 rounded-[6px] border border-border/70 bg-slate-50/70 px-2.5 py-1.5 text-[13px] text-muted-foreground">
            -
          </div>
        );
      }
      const isPreview = Boolean(richPreviewIds[field.id]);
      return (
        <div className="space-y-1.5">
          <div className="flex items-center justify-between">
            <span className="text-[11px] text-muted-foreground">支持基础 HTML 排版，保存与预览均经过 DOMPurify 安全净化</span>
            <Button
              type="button"
              size="xs"
              variant="ghost"
              onClick={() => setRichPreviewIds((prev) => ({ ...prev, [field.id]: !prev[field.id] }))}
            >
              {isPreview ? '返回编辑' : '安全预览'}
            </Button>
          </div>
          {isPreview ? (
            <div
              className="min-h-24 rounded-[6px] border border-border bg-card px-3 py-2 text-[13px] leading-relaxed text-foreground [&_a]:text-primary [&_a]:underline [&_ol]:list-decimal [&_ol]:pl-5 [&_ul]:list-disc [&_ul]:pl-5"
              dangerouslySetInnerHTML={{ __html: safeHtml || '<span class="text-slate-400">暂无内容</span>' }}
            />
          ) : (
            <Textarea
              rows={4}
              placeholder={field.placeholder || `请输入${field.label || '富文本内容'}`}
              value={val === undefined || val === null ? '' : String(val)}
              onChange={(e) => updateField(field.id, e.target.value)}
              onBlur={(e) => updateField(field.id, sanitizeHTML(e.target.value))}
            />
          )}
        </div>
      );
    }

    if (!editable) {
      if (type === 'upload-file' || type === 'upload-image' || type === 'file' || type === 'image' || type === 'upload_file' || type === 'upload_image') {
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

    if (type === 'user' || type === 'employee') {
      return (
        <UnifiedOrgPicker
          mode="user"
          value={val ? Number(val) : undefined}
          onChange={(next) => updateField(field.id, typeof next === 'number' ? next : '')}
          placeholder={field.placeholder || `请选择${field.label || '成员'}`}
        />
      );
    }

    if (type === 'user-multi' || type === 'user_multi') {
      const ids = Array.isArray(val) ? val.map(Number).filter((n) => Number.isFinite(n) && n > 0) : [];
      return (
        <UnifiedOrgPicker
          mode="user"
          multiple
          value={ids}
          onChange={(next) => updateField(field.id, Array.isArray(next) ? next : next ? [next] : [])}
          placeholder={field.placeholder || `请选择${field.label || '多名成员'}`}
        />
      );
    }

    if (type === 'dept') {
      return (
        <UnifiedOrgPicker
          mode="dept"
          value={val ? Number(val) : undefined}
          onChange={(next) => updateField(field.id, typeof next === 'number' ? next : '')}
          placeholder={field.placeholder || `请选择${field.label || '部门'}`}
        />
      );
    }

    if (type === 'dept-multi' || type === 'dept_multi') {
      const ids = Array.isArray(val) ? val.map(Number).filter((n) => Number.isFinite(n) && n > 0) : [];
      return (
        <UnifiedOrgPicker
          mode="dept"
          multiple
          value={ids}
          onChange={(next) => updateField(field.id, Array.isArray(next) ? next : next ? [next] : [])}
          placeholder={field.placeholder || `请选择${field.label || '多个部门'}`}
        />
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
      const isMoney = type === 'money' || type === 'amount';
      return (
        <Input
          type="number"
          min={field.min}
          max={field.max}
          step={isMoney ? '0.01' : 'any'}
          placeholder={field.placeholder || (isMoney ? '请输入金额' : '请输入数值')}
          value={val === undefined || val === null ? '' : String(val)}
          onChange={(e) => {
            const rawStr = e.target.value;
            updateField(field.id, rawStr === '' ? '' : rawStr);
          }}
          onBlur={(e) => {
            const parsed = parseDecimalValue(e.target.value);
            if (parsed !== null) {
              const prec = field.precision ?? (isMoney ? 2 : undefined);
              updateField(field.id, prec !== undefined ? parsed.toFixed(prec) : parsed.toFixed());
            }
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
      isRichTextType(type) ||
      isSubtableType(type) ||
      type === 'divider' ||
      type === 'description' ||
      type === 'alert' ||
      isLayoutContainerType(type);

    if (
      type === 'divider' ||
      type === 'description' ||
      type === 'alert' ||
      isLayoutContainerType(type)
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
      {normalized.filter(isFieldVisible).map((field) => (
        <React.Fragment key={field.id}>{renderWrappedField(field)}</React.Fragment>
      ))}
    </div>
  );
}
