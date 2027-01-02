import * as React from 'react';
import {
  IconChevronDown,
  IconChevronRight,
  IconClipboard,
  IconCopy,
  IconDownload,
  IconPlus,
  IconTrash,
  IconUpload,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Table, TableBody, TableCell, TableFooter, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { toast } from '@/components/ui/toast';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { downloadSubTableTemplate, parseSubTableExcel } from '@/services/workflow';
import type { FormItemDef, SubTableColumnDef } from '@/services/workflow/types';
import { computeAggregation } from './FormulaEngine';

export interface SubTableFieldProps {
  field: FormItemDef;
  formId?: string;
  value: Array<Record<string, unknown>>;
  onChange: (rows: Array<Record<string, unknown>>) => void;
  disabled?: boolean;
  readOnly?: boolean;
}

export function SubTableField({
  field,
  formId,
  value,
  onChange,
  disabled = false,
  readOnly = false,
}: SubTableFieldProps) {
  const rows = Array.isArray(value) ? value : [];
  const columns = field.columns ?? [];
  const editable = !disabled && !readOnly;
  const maxRows = field.maxRows ?? 200;
  const uploadInputRef = React.useRef<HTMLInputElement>(null);
  const [importing, setImporting] = React.useState(false);
  const isMobile = useBreakpoint() === 'mobile';
  const [collapsedRows, setCollapsedRows] = React.useState<Record<number, boolean>>({});

  const toggleRowCollapse = (idx: number) => {
    setCollapsedRows((prev) => ({ ...prev, [idx]: !prev[idx] }));
  };

  const isMoneyType = (type: string) => type === 'currency' || type === 'money';

  const createEmptyRow = (): Record<string, unknown> => {
    const row: Record<string, unknown> = {};
    for (const col of columns) {
      row[col.id] = col.type === 'number' || isMoneyType(col.type) || col.type === 'formula' ? 0 : '';
    }
    return row;
  };

  const addRow = () => {
    if (rows.length >= maxRows) {
      toast.warning(`明细行不能超过 ${maxRows} 行`);
      return;
    }
    onChange([...rows, createEmptyRow()]);
  };

  const duplicateRow = (idx: number) => {
    if (rows.length >= maxRows) return;
    const clone = { ...rows[idx] };
    const next = [...rows];
    next.splice(idx + 1, 0, clone);
    onChange(next);
  };

  const removeRow = (idx: number) => {
    onChange(rows.filter((_, i) => i !== idx));
  };

  const updateCell = (rowIdx: number, colId: string, cellValue: unknown) => {
    const next = rows.map((r, i) => (i === rowIdx ? { ...r, [colId]: cellValue } : r));
    onChange(next);
  };

  const handleExcelImport = async (file: File | undefined) => {
    if (!file || !formId) return;
    setImporting(true);
    try {
      const parsed = await parseSubTableExcel(formId, field.id, file);
      if (parsed.rows.length > 0) {
        onChange([...rows, ...parsed.rows].slice(0, maxRows));
        toast.success(`已导入 ${parsed.validRows} 行明细`);
      }
      if (parsed.errors.length > 0) {
        toast.warning(`有 ${parsed.errors.length} 行校验异常：${parsed.errors[0]}`);
      }
    } catch {
      toast.error('解析明细 Excel 失败');
    } finally {
      setImporting(false);
    }
  };

  const handleClipboardPaste = async () => {
    if (!editable) return;
    try {
      const text = await navigator.clipboard.readText();
      if (!text.trim()) {
        toast.warning('剪贴板为空，请先从 Excel 复制多行数据');
        return;
      }
      const lines = text
        .replace(/\r\n/g, '\n')
        .split('\n')
        .map((l) => l.trimEnd())
        .filter((l) => l.trim().length > 0);

      const editableCols = columns.filter((c) => c.type !== 'formula');
      const parsedRows: Array<Record<string, unknown>> = [];

      for (const line of lines) {
        const cells = line.split('\t');
        // 跳过首行表头粘贴
        if (
          parsedRows.length === 0 &&
          editableCols[0] &&
          cells[0]?.trim() === editableCols[0].label
        ) {
          continue;
        }
        const row = createEmptyRow();
        editableCols.forEach((col, cIdx) => {
          const raw = cells[cIdx]?.trim() ?? '';
          if (col.type === 'number' || isMoneyType(col.type)) {
            const n = Number(raw.replace(/[,¥￥]/g, ''));
            row[col.id] = Number.isFinite(n) ? n : 0;
          } else {
            row[col.id] = raw;
          }
        });
        parsedRows.push(row);
      }

      if (parsedRows.length === 0) {
        toast.warning('未识别到有效行数据');
        return;
      }
      onChange([...rows, ...parsedRows].slice(0, maxRows));
      toast.success(`已从剪贴板粘贴 ${parsedRows.length} 行明细`);
    } catch {
      toast.error('无法读取剪贴板，请确认浏览器已授予剪贴板权限');
    }
  };

  const summaryMap = React.useMemo(() => {
    const map = new Map<string, { label: string; value: number }>();
    for (const s of field.summaryColumns ?? []) {
      const val = computeAggregation(rows, s.columnId, s.aggregation);
      map.set(s.columnId, { label: s.label || s.aggregation, value: val });
    }
    return map;
  }, [field.summaryColumns, rows]);

  const renderCell = (row: Record<string, unknown>, rowIdx: number, col: SubTableColumnDef) => {
    const cellVal = row[col.id];
    if (!editable || col.type === 'formula') {
      const display =
        isMoneyType(col.type) && Number.isFinite(Number(cellVal))
          ? `¥${Number(cellVal).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
          : String(cellVal ?? '-');
      return <span className="font-mono text-xs text-foreground">{display}</span>;
    }

    if (col.type === 'select') {
      return (
        <Select value={String(cellVal ?? '')} onValueChange={(v) => updateCell(rowIdx, col.id, v)}>
          <SelectTrigger className="h-8 text-xs">
            <SelectValue placeholder="请选择" />
          </SelectTrigger>
          <SelectContent>
            {(col.options ?? []).map((opt) => (
              <SelectItem key={opt.value} value={opt.value}>
                {opt.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      );
    }

    if (col.type === 'date') {
      return (
        <Input
          type="date"
          value={String(cellVal ?? '')}
          onChange={(e) => updateCell(rowIdx, col.id, e.target.value)}
          className="h-8 text-xs"
        />
      );
    }

    if (col.type === 'number' || isMoneyType(col.type)) {
      return (
        <Input
          type="number"
          step={isMoneyType(col.type) ? '0.01' : 'any'}
          value={cellVal === undefined || cellVal === null ? '' : String(cellVal)}
          onChange={(e) => {
            const raw = e.target.value;
            updateCell(rowIdx, col.id, raw === '' ? '' : Number(raw));
          }}
          className="h-8 font-mono text-xs"
        />
      );
    }

    return (
      <Input
        value={String(cellVal ?? '')}
        onChange={(e) => updateCell(rowIdx, col.id, e.target.value)}
        placeholder={`输入${col.label}`}
        className="h-8 text-xs"
      />
    );
  };

  return (
    <div className="space-y-2 rounded-[10px] border border-border bg-card p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="text-xs font-medium text-muted-foreground">
          共 {rows.length} 条明细
        </span>
        {editable ? (
          <div className="flex flex-wrap items-center gap-1.5">
            {field.allowClipboardPaste !== false ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="h-7 px-2 text-xs"
                onClick={() => void handleClipboardPaste()}
              >
                <IconClipboard className="mr-1 size-3.5" />
                Excel 粘贴
              </Button>
            ) : null}
            {field.allowExcelImport !== false && formId ? (
              <>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  onClick={() => void downloadSubTableTemplate(formId, field.id, `${field.label || field.id}-模板.xlsx`)}
                >
                  <IconDownload className="mr-1 size-3.5" />
                  模板
                </Button>
                <input
                  ref={uploadInputRef}
                  type="file"
                  accept=".xlsx,.xls"
                  className="hidden"
                  onChange={(e) => {
                    void handleExcelImport(e.target.files?.[0]);
                    e.target.value = '';
                  }}
                />
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  className="h-7 px-2 text-xs"
                  disabled={importing}
                  onClick={() => uploadInputRef.current?.click()}
                >
                  <IconUpload className="mr-1 size-3.5" />
                  {importing ? '解析中…' : '导入 Excel'}
                </Button>
              </>
            ) : null}
            {field.allowAdd !== false ? (
              <Button type="button" size="sm" className="h-7 px-2.5 text-xs" onClick={addRow}>
                <IconPlus className="mr-1 size-3.5" />
                添加一行
              </Button>
            ) : null}
          </div>
        ) : null}
      </div>

      {isMobile ? (
        <div data-slot="subtable-mobile-cards" className="space-y-2.5">
          {rows.length === 0 ? (
            <div className="rounded-[10px] border border-dashed border-border py-6 text-center text-xs text-muted-foreground">
              暂无明细数据{editable ? '，点击上方「添加一行」录入' : ''}
            </div>
          ) : (
            rows.map((row, rIdx) => {
              const collapsed = Boolean(collapsedRows[rIdx]);
              const firstCol = columns[0];
              const previewText = firstCol ? String(row[firstCol.id] ?? '').trim() : '';
              return (
                <div key={rIdx} className="overflow-hidden rounded-[10px] border border-border bg-muted/15">
                  <div className="flex items-center justify-between gap-2 border-b border-border/60 bg-muted/30 px-3 py-2">
                    <button
                      type="button"
                      onClick={() => toggleRowCollapse(rIdx)}
                      className="flex min-h-8 min-w-0 flex-1 cursor-pointer items-center gap-1.5 text-left text-xs font-medium text-foreground"
                    >
                      {collapsed ? (
                        <IconChevronRight className="size-4 shrink-0 text-muted-foreground" />
                      ) : (
                        <IconChevronDown className="size-4 shrink-0 text-muted-foreground" />
                      )}
                      <span className="truncate">
                        第 {rIdx + 1} 行{previewText ? ` · ${previewText}` : ''}
                      </span>
                    </button>
                    {editable ? (
                      <div className="flex shrink-0 items-center gap-1">
                        {field.allowCopyRow !== false ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-sm"
                            aria-label="复制行"
                            onClick={() => duplicateRow(rIdx)}
                          >
                            <IconCopy className="size-3.5" />
                          </Button>
                        ) : null}
                        {field.allowDelete !== false ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon-sm"
                            aria-label="删除行"
                            className="text-muted-foreground hover:text-destructive"
                            onClick={() => removeRow(rIdx)}
                          >
                            <IconTrash className="size-3.5" />
                          </Button>
                        ) : null}
                      </div>
                    ) : null}
                  </div>
                  {!collapsed ? (
                    <div className="space-y-2.5 p-3">
                      {columns.map((col) => (
                        <div key={col.id} className="space-y-1">
                          <div className="text-[11px] font-medium text-muted-foreground">
                            {col.label}
                            {col.required ? <span className="ml-0.5 text-destructive">*</span> : null}
                          </div>
                          <div>{renderCell(row, rIdx, col)}</div>
                        </div>
                      ))}
                    </div>
                  ) : null}
                </div>
              );
            })
          )}
          {summaryMap.size > 0 && rows.length > 0 ? (
            <div className="flex flex-wrap items-center gap-3 rounded-[10px] border border-border bg-muted/30 px-3 py-2 text-xs">
              <span className="font-semibold text-foreground">汇总：</span>
              {columns.map((col) => {
                const sum = summaryMap.get(col.id);
                if (!sum) return null;
                return (
                  <span key={col.id} className="font-mono text-foreground">
                    {col.label} {sum.label}：{sum.value.toLocaleString('zh-CN')}
                  </span>
                );
              })}
            </div>
          ) : null}
        </div>
      ) : (
      <div className="overflow-x-auto rounded-[8px] border border-border">
        <Table>
          <TableHeader>
            <TableRow className="bg-muted/40 hover:bg-muted/40">
              <TableHead className="w-9 px-2 text-center text-xs whitespace-nowrap">#</TableHead>
              {columns.map((col) => (
                <TableHead
                  key={col.id}
                  style={{ minWidth: col.width ? Math.min(col.width, 148) : 112 }}
                  className="px-2 text-xs whitespace-nowrap"
                >
                  {col.label}
                  {col.required ? <span className="ml-0.5 text-destructive">*</span> : null}
                </TableHead>
              ))}
              {editable ? (
                <TableHead className="w-[68px] px-2 text-right text-xs whitespace-nowrap">操作</TableHead>
              ) : null}
            </TableRow>
          </TableHeader>
          <TableBody>
            {rows.length === 0 ? (
              <TableRow>
                <TableCell colSpan={columns.length + (editable ? 2 : 1)} className="py-6 text-center text-xs text-muted-foreground">
                  暂无明细数据{editable ? '，点击「添加一行」或直接粘贴 Excel 行' : ''}
                </TableCell>
              </TableRow>
            ) : (
              rows.map((row, rIdx) => (
                <TableRow key={rIdx}>
                  <TableCell className="px-2 text-center font-mono text-xs text-muted-foreground">{rIdx + 1}</TableCell>
                  {columns.map((col) => (
                    <TableCell key={col.id} className="p-1.5">
                      {renderCell(row, rIdx, col)}
                    </TableCell>
                  ))}
                  {editable ? (
                    <TableCell className="px-1.5 py-1.5 text-right whitespace-nowrap">
                      <div className="inline-flex items-center gap-0.5">
                        {field.allowCopyRow !== false ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            className="size-7"
                            title="复制行"
                            onClick={() => duplicateRow(rIdx)}
                          >
                            <IconCopy className="size-3.5" />
                          </Button>
                        ) : null}
                        {field.allowDelete !== false ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="icon"
                            className="size-7 text-muted-foreground hover:text-destructive"
                            title="删除行"
                            onClick={() => removeRow(rIdx)}
                          >
                            <IconTrash className="size-3.5" />
                          </Button>
                        ) : null}
                      </div>
                    </TableCell>
                  ) : null}
                </TableRow>
              ))
            )}
          </TableBody>
          {summaryMap.size > 0 && rows.length > 0 ? (
            <TableFooter>
              <TableRow className="bg-muted/30">
                <TableCell className="px-2 py-2 text-center text-xs font-semibold whitespace-nowrap">汇总</TableCell>
                {columns.map((col) => {
                  const sum = summaryMap.get(col.id);
                  return (
                    <TableCell
                      key={col.id}
                      className="px-2 py-2 font-mono text-xs font-semibold whitespace-nowrap text-foreground"
                    >
                      {sum ? `${sum.label}：${sum.value.toLocaleString('zh-CN')}` : ''}
                    </TableCell>
                  );
                })}
                {editable ? <TableCell className="px-2 py-2" /> : null}
              </TableRow>
            </TableFooter>
          ) : null}
        </Table>
      </div>
      )}
    </div>
  );
}
